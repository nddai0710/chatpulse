package vn.daijava.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import vn.daijava.common.MessageStatus;
import vn.daijava.common.MessageType;

import java.io.Serializable;

@Getter
@Setter
@Entity
@Table(name = "tbl_message")
public class MessageEntity extends AbstractEntity<Long> implements Serializable {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id", nullable = false)
    private ConversationEntity conversation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", nullable = false)
    private UserEntity sender;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reply_to_message_id")
    private MessageEntity replyTo;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "message_type", nullable = false)
    private MessageType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false)
    private MessageStatus status;

    @Column(name = "is_edited")
    private Boolean isEdited = false;

    @Column(name = "is_pinned")
    private Boolean isPinned = false;

    @Column(name = "pinned_at")
    @Temporal(TemporalType.TIMESTAMP)
    private java.util.Date pinnedAt;

    @Column(name = "pinned_by")
    private Long pinnedBy;
}
