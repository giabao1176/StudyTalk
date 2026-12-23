package vn.edu.course.studytalk.ui.chat;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.ui.profile.ProfileModel;
import vn.edu.course.studytalk.data.chat.ChatRepository.Draft;
import vn.edu.course.studytalk.data.chat.ChatRepository.Message;
import vn.edu.course.studytalk.data.chat.ChatRepository.Room;
import vn.edu.course.studytalk.databinding.ItemChatTextBinding;
import vn.edu.course.studytalk.data.chat.OutboxItem;
import vn.edu.course.studytalk.databinding.ItemMessageBinding;
import vn.edu.course.studytalk.ui.common.StudyAvatar;
import vn.edu.course.studytalk.ui.common.ImagePreviews;

final class ChatAdapter extends ListAdapter<ChatAdapter.Row, ChatAdapter.Holder> {
    static final class Row {
        final String key, body, meta;
        final boolean mine;
        final String room;
        final Draft retry;
        Message attachment;
        Message message;
        private MessageTime time;
        String day, sender, roomTime, peer;
        boolean grouped, groupRoom;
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

    // Reuse the displayed list's presentation data without retaining a separate history cache.
    private static final class MessageTime {
        final String timestamp;
        final ZonedDateTime date;
        final Locale locale;
        final String label;

        MessageTime(String timestamp, ZoneId zone, DateTimeFormatter clock) {
            this.timestamp = timestamp;
            date = Instant.parse(timestamp).atZone(zone);
            locale = clock.getLocale();
            label = clock.format(date);
        }

        boolean matches(String timestamp, ZoneId zone, Locale locale) {
            return this.timestamp.equals(timestamp) && date.getZone().equals(zone) && this.locale.equals(locale);
        }
    }

    private final ChatViewModel model;
    final ImagePreviews previews = new ImagePreviews();
    Runnable photoReady = () -> {};

    @Override public void onViewRecycled(@NonNull Holder holder) {
        if (holder.view != null) previews.cancel(holder.view.chatPhoto);
        super.onViewRecycled(holder);
    }

    ChatAdapter(ChatViewModel model) {
        super(new DiffUtil.ItemCallback<Row>() {
            @Override public boolean areItemsTheSame(@NonNull Row a, @NonNull Row b) {
                return a.key.equals(b.key);
            }

            @Override public boolean areContentsTheSame(@NonNull Row a, @NonNull Row b) {
                return a.mine == b.mine && sameFile(a, b) && a.body.equals(b.body) && a.meta.equals(b.meta)
                        && Objects.equals(a.day, b.day) && Objects.equals(a.sender, b.sender)
                        && Objects.equals(a.peer, b.peer) && Objects.equals(a.roomTime, b.roomTime) && a.groupRoom == b.groupRoom
                        && a.grouped == b.grouped && (a.retry == null) == (b.retry == null) && Objects.equals(a.room, b.room);
            }
        });
        this.model = model;
        setStateRestorationPolicy(StateRestorationPolicy.PREVENT_WHEN_EMPTY);
    }

    List<Row> rows(Context context) {
        List<Row> current = getCurrentList();
        List<Row> result = new ArrayList<>(model.timeline.sent.size());
        Locale locale = context.getResources().getConfiguration().getLocales().get(0);
        DateTimeFormatter clock = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale);
        DateTimeFormatter calendar = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale);
        DateTimeFormatter shortDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale);
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        for (Room room : ConversationList.filterAndSort(model.rooms, model.search)) {
            boolean group = "GROUP".equals(room.type);
            if ((model.roomFilter == R.id.filter_groups && !group)
                    || (model.roomFilter == R.id.filter_direct && group)) continue;
            String preview = room.lastMessage == null ? context.getString(group ? R.string.chat_group : R.string.chat_direct)
                    : room.lastMessage.replace('\n', ' ');
            if (room.unreadCount > 0) {
                String unread = context.getString(R.string.chat_unread_count, room.unreadCount) + " · ";
                // Keep the attachment prefix for bindRoomPreview, ahead of any ellipsized text.
                preview = preview.startsWith("\uD83D\uDCCE ")
                        ? "\uD83D\uDCCE " + unread + preview.substring(3) : unread + preview;
            }
            Row row = new Row(room.id, room.name, preview, false, room.id, null);
            row.groupRoom = group;
            row.peer = room.peerUserId;
            if (room.lastMessageAt != null) {
                ZonedDateTime time = Instant.parse(room.lastMessageAt).atZone(zone);
                row.roomTime = today.equals(time.toLocalDate()) ? clock.format(time) : shortDate.format(time);
            }
            result.add(row);
        }
        ZonedDateTime previous = null;
        String author = null;
        for (Message m : model.timeline.sent.values()) {
            boolean mine = m.senderId.equals(model.user);
            // Appends usually preserve the prefix. Recheck each timestamp in case history shifted it.
            int index = result.size();
            Row displayed = index < current.size() ? current.get(index) : null;
            MessageTime time = displayed == null ? null : displayed.time;
            if (time == null || !time.matches(m.createdAt, zone, locale)) {
                time = new MessageTime(m.createdAt, zone, clock);
            }
            ZonedDateTime date = time.date;
            boolean newDay = previous == null || !previous.toLocalDate().equals(date.toLocalDate());
            boolean grouped = !newDay && m.senderId.equals(author)
                    && date.toEpochSecond() - previous.toEpochSecond() < 300;
            String sender = !mine && model.groupRoom && !grouped ? m.senderName : null;
            String key = m.senderId + m.clientMessageId;
            // A realtime refresh often leaves the visible prefix intact. Only share immutable
            // text rows. Recompute day labels across midnight and keep file actions up to date.
            Row row;
            if (!newDay && canReuseText(displayed, m, key, time, mine, grouped, sender)) {
                row = displayed;
            } else {
                String meta = mine ? context.getString(R.string.chat_sent, time.label) : time.label;
                row = new Row(key, m.attachment == null ? m.body : m.attachment.filename,
                        meta, mine, null, null);
                row.message = m;
                row.time = time;
                row.peer = m.senderId;
                row.attachment = m.attachment == null ? null : m;
                if (newDay) row.day = today.equals(date.toLocalDate()) ? context.getString(R.string.study_today)
                        : calendar.format(date);
                row.grouped = grouped;
                row.sender = sender;
            }
            previous = date;
            author = m.senderId;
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

    private static boolean canReuseText(Row row, Message message, String key, MessageTime time,
                                        boolean mine, boolean grouped, String sender) {
        return row != null && row.message != null && Objects.equals(row.message.id, message.id)
                && row.time == time && row.day == null
                && row.attachment == null && message.attachment == null
                && row.mine == mine && row.grouped == grouped && row.key.equals(key)
                && Objects.equals(row.peer, message.senderId) && Objects.equals(row.sender, sender)
                && Objects.equals(row.body, message.body);
    }

    private static boolean sameFile(Row a, Row b) {
        return a.attachment == b.attachment || (a.attachment != null && b.attachment != null
                && Objects.equals(a.attachment.id, b.attachment.id)
                && Objects.equals(a.attachment.type, b.attachment.type)
                && a.attachment.attachment.size == b.attachment.attachment.size);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        // Only rows with extra controls need the full binding.
        @androidx.annotation.Nullable final ItemMessageBinding view;
        final LinearLayout root;
        final BubbleLayout bubble;
        final TextView body, meta;
        // At most four inexpensive shape drawables, confined to this holder and its theme.
        private final android.util.SparseArray<Drawable> backgrounds = new android.util.SparseArray<>(4);
        private int currentShape;
        private Drawable fileIcon, imageIcon, previewIcon;

        Drawable icon(int resource) {
            if (resource == R.drawable.ic_study_clip && previewIcon != null) return previewIcon;
            if (resource == R.drawable.ic_study_image && imageIcon != null) return imageIcon;
            if (resource == R.drawable.ic_study_file && fileIcon != null) return fileIcon;
            Drawable icon = androidx.core.content.ContextCompat.getDrawable(itemView.getContext(), resource);
            if (icon == null) return null;
            icon = icon.mutate();
            if (resource == R.drawable.ic_study_clip) previewIcon = icon;
            else if (resource == R.drawable.ic_study_image) imageIcon = icon;
            else fileIcon = icon;
            return icon;
        }

        void shape(int resource) {
            if (currentShape == resource) return;
            Drawable background = backgrounds.get(resource);
            if (background == null) {
                background = androidx.core.content.ContextCompat.getDrawable(itemView.getContext(), resource);
                backgrounds.put(resource, background);
            }
            currentShape = resource;
            bubble.setBackground(background);
        }

        Holder(ItemMessageBinding view) {
            super(view.getRoot());
            this.view = view;
            root = view.getRoot();
            bubble = view.bubble;
            body = view.messageBody;
            meta = view.messageMeta;
        }

        Holder(ItemChatTextBinding text) {
            super(text.getRoot());
            view = null;
            root = text.getRoot();
            bubble = text.bubble;
            body = text.messageBody;
            meta = text.messageMeta;
        }
    }

    private static final int TEXT = 0;
    private static final int FILE = 1;
    private static final int ROOM = 2;
    private static final int PLAIN_TEXT = 3;

    @Override public int getItemViewType(int position) {
        Row row = getItem(position);
        if (row.room != null) return ROOM;
        if (row.attachment != null) return FILE;
        return row.day == null && row.sender == null && row.retry == null && row.queued == null ? PLAIN_TEXT : TEXT;
    }

    // A pooled row keeps its typography, width and accessibility role across rebinds.
    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        Context context = parent.getContext();
        LayoutInflater inflater = LayoutInflater.from(context);
        int unit = context.getResources().getDimensionPixelSize(R.dimen.study_space_xs);
        if (type == PLAIN_TEXT) {
            Holder holder = new Holder(ItemChatTextBinding.inflate(inflater, parent, false));
            holder.bubble.setMinimumHeight(12 * unit);
            holder.body.setTypeface(null, android.graphics.Typeface.NORMAL);
            holder.body.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
            installTextMenu(holder);
            return holder;
        }
        ItemMessageBinding view = ItemMessageBinding.inflate(inflater, parent, false);
        boolean room = type == ROOM;
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.bubble.getLayoutParams();
        LinearLayout.LayoutParams content = (LinearLayout.LayoutParams) view.messageContent.getLayoutParams();
        content.width = room ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT;
        content.weight = room ? 1 : 0;
        view.messageContent.setLayoutParams(content);
        view.messageBody.setMaxLines(room ? 1 : Integer.MAX_VALUE);
        view.messageBody.setEllipsize(room ? TextUtils.TruncateAt.END : null);
        view.messageBody.setTypeface(null, room || type == FILE ? android.graphics.Typeface.BOLD
                : android.graphics.Typeface.NORMAL);
        view.messageContent.setGravity(Gravity.START);
        view.messageBody.setAutoLinkMask(!room && type == TEXT ? android.text.util.Linkify.WEB_URLS : 0);
        params.width = !room ? ViewGroup.LayoutParams.WRAP_CONTENT : ViewGroup.LayoutParams.MATCH_PARENT;
        view.bubble.setMinimumHeight((room ? 18 : 12) * unit);
        view.messageMeta.setTextSize(room ? 14 : 12);
        view.messageBody.setTextSize(16);
        LinearLayout.LayoutParams meta = (LinearLayout.LayoutParams) view.messageMeta.getLayoutParams();
        meta.gravity = room ? Gravity.START : Gravity.END;
        view.messageMeta.setLayoutParams(meta);
        view.messageMeta.setGravity(room ? Gravity.START : Gravity.END);
        view.messageMeta.setMaxLines(!room ? Integer.MAX_VALUE : 2);
        view.messageMeta.setEllipsize(!room ? null : TextUtils.TruncateAt.END);
        view.messageBody.setTextColor(context.getColor(R.color.study_text));
        if (room) {
            int edge = context.getResources().getDimensionPixelSize(R.dimen.study_space_medium);
            view.bubble.setPaddingRelative(edge, 2 * unit, edge, 2 * unit);
            view.messageBody.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            view.roomTime.setTextSize(12);
        }
        view.bubble.setLayoutParams(params);
        view.bubble.setClickable(type != TEXT);
        view.bubble.setFocusable(type != TEXT);
        if (type == TEXT) view.bubble.setForeground(null);
        view.roomDivider.setVisibility(room ? View.VISIBLE : View.GONE);
        Holder holder = new Holder(view);
        if (type == TEXT) installTextMenu(holder);
        return holder;
    }

    // Resolve the bound row again after a scroll, a refresh or a change of room.
    private Row textRow(Holder holder) {
        int index = holder.getBindingAdapterPosition();
        if (index == RecyclerView.NO_POSITION || model.user == null || model.id == null) return null;
        Row row = getItem(index);
        return row.room == null && row.attachment == null && row.body != null ? row : null;
    }

    private void installTextMenu(Holder holder) {
        holder.bubble.setOnClickListener(anchor -> {
            Row selected = textRow(holder);
            if (selected == null) return;
            Context context = anchor.getContext();
            String room = model.id;
            String user = model.user;
            androidx.appcompat.widget.PopupMenu menu = new androidx.appcompat.widget.PopupMenu(context, anchor);
            menu.getMenu().add(R.string.loop_copy).setOnMenuItemClickListener(action -> {
                if (!anchor.isAttachedToWindow() || !room.equals(model.id) || !user.equals(model.user)
                        || selected != textRow(holder)) return true;
                android.content.ClipData clip = android.content.ClipData.newPlainText(
                        context.getString(R.string.app_name), selected.body);
                android.os.PersistableBundle extras = new android.os.PersistableBundle();
                extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
                clip.getDescription().setExtras(extras);
                context.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);
                if (android.os.Build.VERSION.SDK_INT < 33) {
                    android.widget.Toast.makeText(context, R.string.ai_copied, android.widget.Toast.LENGTH_SHORT).show();
                }
                return true;
            });
            menu.show();
        });
        holder.bubble.setOnLongClickListener(View::performClick);
        holder.bubble.setFocusable(true);
    }

    private static void bindFile(Holder holder, Row row, Context context, boolean image) {
        Drawable icon = holder.icon(image ? R.drawable.ic_study_image : R.drawable.ic_study_file);
        if (icon != null) icon.setTint(context.getColor(row.mine
                ? R.color.study_outgoing_meta : R.color.study_primary_dark));
        holder.body.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
        holder.body.setContentDescription(context.getString(R.string.chat_file_open, row.body));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        Row row = getItem(position);
        Context context = holder.itemView.getContext();
        boolean room = row.room != null;
        if (holder.view != null) bindDetails(holder, row, room, context);
        holder.body.setMovementMethod(null);
        holder.body.setFocusable(false);
        holder.body.setClickable(false);
        holder.root.setGravity(row.mine ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) holder.bubble.getLayoutParams();
        int gap = room || row.grouped ? 0 : context.getResources().getDimensionPixelSize(R.dimen.study_space_small);
        if (params.topMargin != gap) {
            params.topMargin = gap;
            holder.bubble.setLayoutParams(params);
        }
        if (!room) {
            holder.shape(row.mine ? (row.grouped ? R.drawable.chat_out_joined : R.drawable.chat_out)
                    : (row.grouped ? R.drawable.chat_in_joined : R.drawable.chat_in));
        }
        holder.body.setText(row.body);
        holder.meta.setText(row.attachment == null ? row.meta : context.getString(
                R.string.emerald_file_meta, android.text.format.Formatter.formatShortFileSize(
                        context, row.attachment.attachment.size), row.meta));
        holder.meta.setTextColor(context.getColor(row.retry != null ? R.color.study_error : row.mine ? R.color.study_outgoing_meta : R.color.study_secondary));
        if (room) bindRoomPreview(holder, row, context);
    }

    private void bindDetails(Holder holder, Row row, boolean room, Context context) {
        ItemMessageBinding view = holder.view;
        view.messageDay.setVisibility(row.day == null ? View.GONE : View.VISIBLE);
        if (row.day != null) view.messageDay.setText(row.day);
        view.messageSender.setVisibility(row.sender == null ? View.GONE : View.VISIBLE);
        if (row.sender != null) {
            view.messageSender.setText(row.sender);
            view.messageSender.setTextColor(StudyAvatar.ink(context, row.sender));
        }
        if (row.attachment != null) {
            boolean photo = "IMAGE".equals(row.attachment.type);
            previews.bind(view.chatPhoto, view.previewStatus, photo ? row.attachment.id : null,
                    photo ? model.preview(row.attachment) : null, model::previewDenied, photoReady);
            bindFile(holder, row, context, photo);
        }
        view.roomTime.setVisibility(row.roomTime == null ? View.GONE : View.VISIBLE);
        if (row.roomTime != null) view.roomTime.setText(row.roomTime);
        view.roomGroup.setVisibility(room && row.groupRoom ? View.VISIBLE : View.GONE);
        view.roomAvatar.setVisibility(room && !row.groupRoom ? View.VISIBLE : View.GONE);
        if (room && !row.groupRoom) ProfileModel.avatar(view.roomAvatar, row.peer, row.body);
        if (!room && row.sender != null) ProfileModel.link(view.messageSender, row.peer);
        if (room) view.bubble.setOnClickListener(v -> model.open(row.room));
        else if (row.attachment != null) view.bubble.setOnClickListener(v -> model.openFile(row.attachment));
        boolean canRetry = row.queued != null && "FAILED".equals(row.queued.state);
        view.retry.setVisibility(row.retry != null || canRetry ? View.VISIBLE : View.GONE);
        view.retry.setOnClickListener(v -> { if (row.queued != null) model.retryOutbox(row.queued); else model.send(row.retry); });
        boolean canDiscard = row.queued != null && !"SENDING".equals(row.queued.state);
        view.discard.setVisibility(canDiscard ? View.VISIBLE : View.GONE);
        view.discard.setOnClickListener(v -> model.discardOutbox(row.queued));
    }

    private static void bindRoomPreview(Holder holder, Row row, Context context) {
        TextView meta = holder.meta;
        meta.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0);
        int unit = context.getResources().getDimensionPixelSize(R.dimen.study_space_xs);
        if (row.meta.startsWith("\uD83D\uDCCE ")) {
            Drawable clip = holder.icon(R.drawable.ic_study_clip);
            if (clip != null) {
                clip.setTint(context.getColor(R.color.study_secondary));
                clip.setBounds(0, 0, unit * 4, unit * 4);
                meta.setCompoundDrawablesRelative(clip, null, null, null);
                meta.setCompoundDrawablePadding(unit);
                meta.setText(row.meta.substring(3));
            }
        }
    }
}
