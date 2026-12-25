package id.koperasi.loan;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

interface LoanRepository extends JpaRepository<Loan, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select loan from Loan loan where loan.id = :id")
    Optional<Loan> lock(long id);

    @EntityGraph(attributePaths = "member")
    List<Loan> findAllByOrderByIdDesc(Limit limit);

    @EntityGraph(attributePaths = "member")
    List<Loan> findByStatusOrderByIdDesc(Status status, Limit limit);

    @EntityGraph(attributePaths = "member")
    List<Loan> findByMemberIdOrderByIdDesc(long memberId);

    @Query("select count(loan) > 0 from Loan loan where loan.member.id = :memberId and loan.status not in (PAID, REJECTED)")
    boolean hasOpenLoan(long memberId);
}
