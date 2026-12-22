package vn.edu.course.studytalk.data.chat;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.Entity;
import androidx.room.Index;

/** A locally queued request. The account and message identifiers never change on retry. */
@Entity(tableName = "chat_outbox", primaryKeys = {"accountId", "conversationId", "clientMessageId"},
        indices = {@Index(value = {"accountId", "createdAt"})})
public final class OutboxItem {
    @NonNull public final String accountId;
    @NonNull public final String conversationId;
    @NonNull public final String clientMessageId;
    @NonNull public final String type;
    @NonNull public final String body;
    @Nullable public final String mime;
    @Nullable public final String fileName;
    @Nullable public final String localFile;
    public final long createdAt;
    @NonNull public final String state;
    public final int errorCode;

    public OutboxItem(@NonNull String accountId, @NonNull String conversationId,
                      @NonNull String clientMessageId, @NonNull String type, @NonNull String body,
                      @Nullable String mime, @Nullable String fileName, @Nullable String localFile,
                      long createdAt, @NonNull String state, int errorCode) {
        this.accountId = accountId;
        this.conversationId = conversationId;
        this.clientMessageId = clientMessageId;
        this.type = type;
        this.body = body;
        this.mime = mime;
        this.fileName = fileName;
        this.localFile = localFile;
        this.createdAt = createdAt;
        this.state = state;
        this.errorCode = errorCode;
    }
}
