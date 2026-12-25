package id.koperasi.member;

import id.koperasi.ledger.Account;

public enum SavingsType {
    PRINCIPAL(Account.PRINCIPAL, "Simpanan pokok"),
    MANDATORY(Account.MANDATORY, "Simpanan wajib"),
    VOLUNTARY(Account.VOLUNTARY, "Simpanan sukarela");

    final String account;
    final String label;

    SavingsType(String account, String label) {
        this.account = account;
        this.label = label;
    }
}
