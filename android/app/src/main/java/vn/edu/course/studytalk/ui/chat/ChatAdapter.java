package vn.edu.course.studytalk.ui.chat;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.chat.ChatRepository.Draft;
import vn.edu.course.studytalk.data.chat.ChatRepository.Message;
import vn.edu.course.studytalk.data.chat.ChatRepository.Room;
import vn.edu.course.studytalk.data.chat.OutboxItem;
import vn.edu.course.studytalk.databinding.ItemMessageBinding;

final class ChatAdapter extends ListAdapter<ChatAdapter.Row, ChatAdapter.Holder> {
    static final class Row {
        final String key, body, meta;
        final boolean mine;
        final String room;
        final Draft retry;
        Message attachment;
        Message message;
        OutboxItem queued;

        Row(String key, String body, String meta, boolean mine, String room, Draft retry) {
            this.key = key;
            this.body = body;
            this.meta = meta;
            this.mine = mine;
            this.room = room;
            this.retry = retry;
        }
    }

    private final ChatViewModel model;

    ChatAdapter(ChatViewModel model) {
        super(new DiffUtil.ItemCallback<Row>() {
            @Override public boolean areItemsTheSame(@NonNull Row a, @NonNull Row b) {
                return a.key.equals(b.key);
            }

            @Override public boolean areContentsTheSame(@NonNull Row a, @NonNull Row b) {
                return a.mine == b.mine && a.body.equals(b.body) && a.meta.equals(b.meta)
                        && (a.retry == null) == (b.retry == null) && Objects.equals(a.room, b.room);
            }
        });
        this.model = model;
        setStateRestorationPolicy(StateRestorationPolicy.PREVENT_WHEN_EMPTY);
    }

    List<Row> rows(Context context) {
        List<Row> result = new ArrayList<>();
        DateTimeFormatter clock = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT)
                .withLocale(context.getResources().getConfiguration().getLocales().get(0))
                .withZone(ZoneId.systemDefault());
        for (Room room : ConversationList.filterAndSort(model.rooms, model.search)) {
            String kind = context.getString("GROUP".equals(room.type) ? R.string.chat_group : R.string.chat_direct);
            String preview = room.lastMessage == null ? kind : context.getString(R.string.chat_preview,
                    kind, room.lastMessage.replace('\n', ' '), clock.format(Instant.parse(room.lastMessageAt)));
            if (room.unreadCount > 0) preview += " · " + context.getString(R.string.chat_unread_count, room.unreadCount);
            result.add(new Row(room.id, room.name, preview, false, room.id, null));
        }
        for (Message m : model.timeline.sent.values()) {
            boolean mine = m.senderId.equals(model.user);
            String time = clock.format(Instant.parse(m.createdAt));
            String meta = mine ? context.getString(R.string.chat_sent, time)
                    : context.getString(R.string.chat_received, m.senderName, time);
            Row row = new Row(m.senderId + m.clientMessageId,
                    m.attachment == null ? m.body : context.getString(R.string.chat_file_open, m.attachment.filename), meta, mine, null, null);
            row.message = m;
            if (m.attachment != null) row.attachment = m;
            result.add(row);
        }
        for (OutboxItem pending : model.outboxItems) {
            boolean acknowledged = false;
            for (Message sent : model.timeline.sent.values()) {
                if (pending.accountId.equals(sent.senderId) && pending.clientMessageId.equals(sent.clientMessageId)) {
                    acknowledged = true;
                    break;
                }
            }
            if (acknowledged) continue;
            int status = "FAILED".equals(pending.state) ? R.string.chat_failed :
                    "SENDING".equals(pending.state) ? R.string.chat_sending : R.string.chat_queued;
            String body = "FILE".equals(pending.type) ? context.getString(R.string.chat_queued_file, pending.body) : pending.body;
            Row row = new Row(pending.accountId + pending.clientMessageId, body, context.getString(status), true, null, null);
            row.queued = pending;
            result.add(row);
        }
        for (Draft draft : model.timeline.failed.values()) {
            String key = model.user + draft.clientMessageId;
            if (result.stream().noneMatch(row -> row.key.equals(key))) result.add(new Row(key, draft.body,
                    context.getString(R.string.chat_failed), true, null, draft));
        }
        Draft draft = model.timeline.sending;
        if (draft != null) {
            String key = model.user + draft.clientMessageId;
            if (result.stream().noneMatch(row -> row.key.equals(key))) result.add(new Row(key, draft.body,
                    context.getString(R.string.chat_sending), true, null, null));
        }
        return result;
    }

    String messageIdAt(int position) {
        if (position < 0 || position >= getItemCount()) return null;
        Message message = getItem(position).message;
        return message == null ? null : message.id;
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemMessageBinding view;
        Holder(ItemMessageBinding view) {
            super(view.getRoot());
            this.view = view;
        }
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(ItemMessageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        Row row = getItem(position);
        ItemMessageBinding view = holder.view;
        Context context = view.getRoot().getContext();
        view.getRoot().setGravity(row.mine ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.bubble.getLayoutParams();
        params.width = row.room == null ? ViewGroup.LayoutParams.WRAP_CONTENT : ViewGroup.LayoutParams.MATCH_PARENT;
        int gap = row.room == null ? context.getResources().getDimensionPixelSize(R.dimen.study_space_large) : 0;
        params.setMarginStart(row.mine ? gap : 0);
        params.setMarginEnd(row.mine ? 0 : gap);
        view.bubble.setLayoutParams(params);
        view.bubble.setBackgroundResource(row.mine ? R.drawable.chat_out : R.drawable.chat_in);
        view.bubble.setOnClickListener(row.room != null ? v -> model.open(row.room)
                : row.attachment != null ? v -> model.openFile(row.attachment) : null);
        view.bubble.setClickable(row.room != null || row.attachment != null);
        view.bubble.setFocusable(row.room != null || row.attachment != null);
        view.messageBody.setText(row.body);
        view.messageMeta.setText(row.meta);
        view.messageMeta.setMaxLines(row.room == null ? Integer.MAX_VALUE : 2);
        view.messageMeta.setEllipsize(row.room == null ? null : TextUtils.TruncateAt.END);
        view.messageBody.setTextColor(context.getColor(row.mine ? R.color.study_on_primary : R.color.study_text));
        view.messageMeta.setTextColor(context.getColor(row.mine ? R.color.study_on_primary : R.color.study_secondary));
        boolean canRetry = row.queued != null && "FAILED".equals(row.queued.state);
        view.retry.setVisibility(row.retry != null || canRetry ? View.VISIBLE : View.GONE);
        view.retry.setOnClickListener(v -> { if (row.queued != null) model.retryOutbox(row.queued); else model.send(row.retry); });
        boolean canDiscard = row.queued != null && !"SENDING".equals(row.queued.state);
        view.discard.setVisibility(canDiscard ? View.VISIBLE : View.GONE);
        view.discard.setOnClickListener(v -> model.discardOutbox(row.queued));
    }
}
