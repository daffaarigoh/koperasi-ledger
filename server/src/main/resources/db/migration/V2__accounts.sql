-- One row at most: its key can only be true. Creating it is what finishes the first setup.
create table cooperative (
  id boolean primary key default true check (id),
  name text not null
);

alter table users
  add column active boolean not null default true,
  -- True while someone still has the temporary password a manager gave them.
  add column must_change_password boolean not null default false;
