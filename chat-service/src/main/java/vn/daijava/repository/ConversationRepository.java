package vn.daijava.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import vn.daijava.model.ConversationEntity;

@Repository
public interface ConversationRepository extends JpaRepository<ConversationEntity, Long> {

    @Query("SELECT c FROM ConversationEntity c JOIN c.members m WHERE m.user.id = :userId AND c.status = 'ACTIVE'")
    Page<ConversationEntity> findConversationsByUserId(Long userId, Pageable pageable);
}
