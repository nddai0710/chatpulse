package vn.daijava.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import vn.daijava.common.MessageReadStatus;
import vn.daijava.model.MessageEntity;
import vn.daijava.model.MessageStatusEntity;

import java.util.List;
import java.util.Optional;

@Repository
public interface MessageStatusRepository extends JpaRepository<MessageStatusEntity, Integer> {

    List<MessageStatusEntity> findByMessageId(Long messageId);

    Optional<MessageStatusEntity> findByMessageIdAndUserId(Long messageId, Long userId);

    boolean existsByMessageIdAndUserIdAndStatus(Long messageId, Long userId, MessageReadStatus status);

    @Query("SELECT m FROM MessageEntity m WHERE m.conversation.id = :conversationId " +
           "AND m.sender.id != :userId AND m.status = vn.daijava.common.MessageStatus.SENT " +
           "AND NOT EXISTS (SELECT ms FROM MessageStatusEntity ms WHERE ms.message.id = m.id AND ms.user.id = :userId AND ms.status = vn.daijava.common.MessageReadStatus.READ)")
    List<MessageEntity> findUnreadMessages(@Param("conversationId") Long conversationId, @Param("userId") Long userId);

    @Query("SELECT COUNT(m) FROM MessageEntity m WHERE m.conversation.id = :conversationId " +
           "AND m.sender.id != :userId AND m.status = vn.daijava.common.MessageStatus.SENT " +
           "AND NOT EXISTS (SELECT ms FROM MessageStatusEntity ms WHERE ms.message.id = m.id AND ms.user.id = :userId AND ms.status = vn.daijava.common.MessageReadStatus.READ)")
    long countUnreadMessages(@Param("conversationId") Long conversationId, @Param("userId") Long userId);
}
