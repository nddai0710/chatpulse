package vn.daijava.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.daijava.model.ConversationMemberEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationMemberRepository extends JpaRepository<ConversationMemberEntity, Integer> {

    List<ConversationMemberEntity> findByConversationId(Long conversationId);

    Optional<ConversationMemberEntity> findByConversationIdAndUserId(Long conversationId, Long userId);

    boolean existsByConversationIdAndUserId(Long conversationId, Long userId);
}
