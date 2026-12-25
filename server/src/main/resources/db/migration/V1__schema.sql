-- All money is whole rupiah in bigint columns.

create table members (
  id bigint generated always as identity primary key,
  number text not null unique,
  name text not null,
  department text not null,
  joined_on date not null
);

create table users (
  id bigint generated always as identity primary key,
  email text not null unique,
  password_hash text not null,
  name text not null,
  role text not null check (role in ('MEMBER', 'OFFICER', 'MANAGER', 'AUDITOR')),
  -- Staff can be members too, which is why nobody may process their own money.
  member_id bigint unique references members
);

create table accounts (
  code text primary key,
  name text not null,
  type text not null check (type in ('ASSET', 'LIABILITY', 'EQUITY', 'INCOME'))
);
insert into accounts values
  ('1101', 'Kas', 'ASSET'),
  ('1201', 'Piutang Pinjaman', 'ASSET'),
  ('2101', 'Simpanan Sukarela', 'LIABILITY'),
  ('3101', 'Simpanan Pokok', 'EQUITY'),
  ('3102', 'Simpanan Wajib', 'EQUITY'),
  ('3201', 'Modal Awal', 'EQUITY'),
  ('4101', 'Pendapatan Bunga', 'INCOME'),
  ('4102', 'Pendapatan Denda', 'INCOME');

create table loans (
  id bigint generated always as identity primary key,
  member_id bigint not null references members,
  amount bigint not null check (amount between 500000 and 20000000),
  months int not null check (months between 3 and 24),
  method text not null check (method in ('FLAT', 'DECLINING')),
  -- Interest per month in basis points: 100 is 1%.
  rate_bp int not null check (rate_bp > 0),
  purpose text not null,
  status text not null check (status in ('SUBMITTED', 'CHECKED', 'APPROVED', 'ACTIVE', 'PAID', 'REJECTED')),
  submitted_by bigint not null references users,
  submitted_on date not null,
  checked_by bigint references users,
  checked_on date,
  check_note text,
  approved_by bigint references users,
  approved_on date,
  disbursed_by bigint references users,
  disbursed_on date,
  rejected_by bigint references users,
  rejected_on date,
  reject_reason text,
  -- No single person can take a loan from request to cash, whatever the application does.
  constraint loans_four_eyes check (
    submitted_by <> all (array_remove(array[checked_by, approved_by, disbursed_by, rejected_by], null))
    and checked_by <> approved_by
    and approved_by <> disbursed_by
  ),
  constraint loans_steps_in_order check (
    (status not in ('CHECKED', 'APPROVED', 'ACTIVE', 'PAID') or checked_by is not null)
    and (status not in ('APPROVED', 'ACTIVE', 'PAID') or approved_by is not null)
    and (status not in ('ACTIVE', 'PAID') or disbursed_by is not null)
    and (status <> 'REJECTED' or rejected_by is not null)
  )
);
create unique index one_open_loan_per_member on loans (member_id) where status not in ('PAID', 'REJECTED');

create table journal_entries (
  id bigint generated always as identity primary key,
  entry_date date not null,
  kind text not null check (kind in ('OPENING', 'DEPOSIT', 'WITHDRAWAL', 'DISBURSEMENT', 'INSTALLMENT', 'REVERSAL')),
  description text not null,
  member_id bigint references members,
  loan_id bigint references loans,
  -- An entry can be reversed only once.
  reverses_id bigint unique references journal_entries,
  created_by bigint references users,
  created_at timestamptz not null default now(),
  -- Lines may only be added by the transaction that made the entry.
  transaction_id xid8 not null default pg_current_xact_id(),
  check ((kind = 'REVERSAL') = (reverses_id is not null))
);
create index on journal_entries (member_id);
create index on journal_entries (entry_date);

create table journal_lines (
  id bigint generated always as identity primary key,
  entry_id bigint not null references journal_entries,
  account_code text not null references accounts,
  debit bigint not null default 0 check (debit >= 0),
  credit bigint not null default 0 check (credit >= 0),
  check ((debit = 0) <> (credit = 0))
);
create index on journal_lines (entry_id);
create index on journal_lines (account_code);

create table installments (
  id bigint generated always as identity primary key,
  loan_id bigint not null references loans,
  number int not null,
  due_on date not null,
  principal bigint not null check (principal > 0),
  interest bigint not null check (interest >= 0),
  penalty bigint not null default 0 check (penalty >= 0),
  paid_on date,
  entry_id bigint unique references journal_entries,
  unique (loan_id, number),
  check ((paid_on is null) = (entry_id is null))
);

create table audit_log (
  id bigint generated always as identity primary key,
  at timestamptz not null default now(),
  user_id bigint references users,
  action text not null,
  entity text not null,
  entity_id bigint not null,
  before jsonb,
  after jsonb
);

create table idempotency_keys (
  user_id bigint not null references users,
  key uuid not null,
  request_hash text not null,
  response jsonb,
  created_at timestamptz not null default now(),
  primary key (user_id, key)
);

-- Journal and audit rows can only be added.
create function refuse_change() returns trigger language plpgsql as $$
begin
  raise exception '% can only be added, never changed or deleted', tg_table_name using errcode = 'restrict_violation';
end $$;
create trigger append_only before update or delete or truncate on journal_entries for each statement execute function refuse_change();
create trigger append_only before update or delete or truncate on journal_lines for each statement execute function refuse_change();
create trigger append_only before update or delete or truncate on audit_log for each statement execute function refuse_change();

create function refuse_late_line() returns trigger language plpgsql as $$
begin
  if (select transaction_id from journal_entries where id = new.entry_id) is distinct from pg_current_xact_id() then
    raise exception 'journal entry % is already closed', new.entry_id using errcode = 'restrict_violation';
  end if;
  return new;
end $$;
create trigger only_with_entry before insert on journal_lines for each row execute function refuse_late_line();

-- Checked when the transaction commits, after all lines are in.
create function check_balanced() returns trigger language plpgsql as $$
declare
  total_debit bigint;
  total_credit bigint;
begin
  select coalesce(sum(debit), 0), coalesce(sum(credit), 0) into total_debit, total_credit
  from journal_lines where entry_id = new.id;
  if total_debit = 0 or total_debit <> total_credit then
    raise exception 'journal entry % is not balanced: debit %, credit %', new.id, total_debit, total_credit
      using errcode = 'check_violation';
  end if;
  return null;
end $$;
create constraint trigger balanced after insert on journal_entries
  deferrable initially deferred for each row execute function check_balanced();
