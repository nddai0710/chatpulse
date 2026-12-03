package vn.daijava.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.daijava.model.MessageReactionEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageReactionRepository extends JpaRepository<MessageReactionEntity, Long> {

    List<MessageReactionEntity> findByMessageId(Long messageId);

    List<MessageReactionEntity> findByMessageIdIn(List<Long> messageIds);

    Optional<MessageReactionEntity> findByMessageIdAndUserId(Long messageId, Long userId);

    void deleteByMessageIdAndUserId(Long messageId, Long userId);
}

