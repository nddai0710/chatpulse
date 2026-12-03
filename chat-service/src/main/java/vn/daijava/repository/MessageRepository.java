package vn.daijava.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.daijava.common.MessageStatus;
import vn.daijava.model.MessageEntity;

import java.util.Optional;

@Repository
public interface MessageRepository extends JpaRepository<MessageEntity, Long> {

    Page<MessageEntity> findByConversationIdAndStatusOrderByCreatedAtDesc(Long conversationId, MessageStatus status, Pageable pageable);

    Page<MessageEntity> findByConversationIdAndStatusAndContentContainingIgnoreCaseOrderByCreatedAtDesc(Long conversationId, MessageStatus status, String keyword, Pageable pageable);

    Optional<MessageEntity> findFirstByConversationIdAndStatusOrderByCreatedAtDesc(Long conversationId, MessageStatus status);

    java.util.List<MessageEntity> findByConversationIdAndStatusAndIsPinnedTrueOrderByPinnedAtDesc(Long conversationId, MessageStatus status);
}
