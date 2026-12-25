package id.koperasi.loan;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** A member as shown next to a loan. */
@Entity
@Immutable
@Table(name = "members")
class Borrower {
    @Id private Long id;
    private String number;
    private String name;

    protected Borrower() {}

    // Hibernate loads the row on the first method call, so other classes never read the fields directly.
    public Long id() {
        return id;
    }

    public String number() {
        return number;
    }

    public String name() {
        return name;
    }
}
