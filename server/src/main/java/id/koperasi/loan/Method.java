package id.koperasi.loan;

/** How interest is counted, with the interest per month in basis points (100 is 1%). */
public enum Method {
    /** Interest on the original loan, the same every month. */
    FLAT(100),
    /** Interest on what is still owed, so it goes down every month. */
    DECLINING(150);

    final int rateBp;

    Method(int rateBp) {
        this.rateBp = rateBp;
    }
}
