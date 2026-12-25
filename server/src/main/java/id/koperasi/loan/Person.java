package id.koperasi.loan;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** A user as shown next to a loan: only an id and a name. */
@Entity
@Immutable
@Table(name = "users")
class Person {
    @Id private Long id;
    private String name;

    protected Person() {}

    // Hibernate loads the row on the first method call, so other classes never read the fields directly.
    public Long id() {
        return id;
    }

    public String name() {
        return name;
    }
}
