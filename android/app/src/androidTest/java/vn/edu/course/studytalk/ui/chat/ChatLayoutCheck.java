package vn.edu.course.studytalk.ui.chat;

import android.app.Application;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import vn.edu.course.studytalk.R;
import vn.edu.course.studytalk.data.chat.ChatRepository.Draft;
import vn.edu.course.studytalk.data.chat.ChatRepository.Message;
import vn.edu.course.studytalk.data.chat.OutboxItem;

/** Exercises the actual layouts with in-memory boundary cases only. Never opens a session or calls the API. */
public final class ChatLayoutCheck {
    private ChatLayoutCheck() {}

    public static void run(Instrumentation device) {
        device.runOnMainSync(() -> {
            Context context = new ContextThemeWrapper(device.getTargetContext(), R.style.Theme_StudyTalk);
            ChatViewModel model = new ChatViewModel((Application) context.getApplicationContext());
            model.user = "self";
            model.groupRoom = true;
            ChatAdapter adapter = new ChatAdapter(model);
            check(adapter.rows(context).isEmpty(), "Initial timeline");
            LocalDate start = LocalDate.of(2025, 1, 1);
            String longName = "Nguyễn Thành Nam – Nhóm học phát triển ứng dụng Android và hệ thống phân tán";
            for (int i = 0; i < 120; i++) {
                Message m = new Message();
                m.id = Integer.toString(i);
                m.clientMessageId = m.id;
                m.senderName = longName;
                m.senderId = (i / 3) % 2 == 0 ? "other" : model.user;
                m.createdAt = start.plusDays(i / 60).atTime(10, i % 60)
                        .atZone(ZoneId.systemDefault()).toInstant().toString();
                m.body = i == 0 ? longName + "\n" + longName + " \uD83D\uDCDA" : m.id;
                if (i == 2) m.body = "https://example.com/";
                model.timeline.accept(m, model.user);
            }
            List<ChatAdapter.Row> rows = adapter.rows(context);
            check(rows.size() == 120 && rows.get(0).day != null && rows.get(59).day == null
                    && rows.get(60).day != null, "Local date separators");
            check(rows.get(0).sender != null && rows.get(1).sender == null && rows.get(1).grouped
                    && rows.get(3).mine && !rows.get(3).grouped, "Sender groups");
            RecyclerView list = new RecyclerView(context);
            LinearLayoutManager layout = new LinearLayoutManager(context);
            list.setLayoutManager(layout);
            list.setAdapter(adapter);
            adapter.submitList(rows);
            checkCacheLimits(rows);
            checkUpdates(device, context, model, adapter, rows);
            checkTextRows(device, list, adapter, rows);
            int width = Math.round(288 * context.getResources().getDisplayMetrics().density);
            int exactly = View.MeasureSpec.EXACTLY;
            list.measure(View.MeasureSpec.makeMeasureSpec(width, exactly), View.MeasureSpec.makeMeasureSpec(width, exactly));
            list.layout(0, 0, width, width);
            View first = layout.findViewByPosition(0);
            check(first != null, "Missing first row");
            wrapped(first.findViewById(R.id.message_body));
            wrapped(first.findViewById(R.id.message_sender));
            list.scrollBy(0, 1000 * width);
            check(layout.findLastVisibleItemPosition() == 119, "End of timeline");
            list.scrollBy(0, -1000 * width);
            check(layout.findFirstVisibleItemPosition() == 0, "Start of timeline");
            checkReverseScroll(device, list, layout, rows, width);
            checkName(context, list, width, R.layout.item_study_group, R.id.group_name, longName);
            checkName(context, list, width, R.layout.item_group_roster_member, R.id.member_name, longName);
            list.setAdapter(null);
            checkRetry(context, list, model);
            checkQueuedControls(context, list);
        });
    }

    private static void checkRetry(Context context, RecyclerView list, ChatViewModel model) {
        model.timeline.sending = new Draft("Retry");
        model.timeline.fail();
        ChatAdapter adapter = new ChatAdapter(model);
        adapter.submitList(adapter.rows(context));
        int last = adapter.getItemCount() - 1;
        ChatAdapter.Holder failed = adapter.onCreateViewHolder(list, adapter.getItemViewType(last));
        adapter.onBindViewHolder(failed, last);
        check(adapter.messageIdAt(last) == null, "Failed drafts cannot advance a read receipt");
        View retry = failed.itemView.findViewById(R.id.retry);
        check(retry != null && retry.getVisibility() == View.VISIBLE && retry.hasOnClickListeners(),
                "Failed messages still offer retry");
        adapter.onViewRecycled(failed);
    }

    private static void checkQueuedControls(Context context, RecyclerView list) {
        ChatViewModel model = new ChatViewModel((Application) context.getApplicationContext());
        model.user = "self";
        model.outboxItems = java.util.Arrays.asList(
                new OutboxItem("self", "room", "one", "TEXT", "Waiting", null, null, null, 1, "QUEUED", 0),
                new OutboxItem("self", "room", "two", "TEXT", "Sending", null, null, null, 2, "SENDING", 0),
                new OutboxItem("self", "room", "three", "TEXT", "Failed", null, null, null, 3, "FAILED", 400));
        ChatAdapter adapter = new ChatAdapter(model);
        adapter.submitList(adapter.rows(context));
        for (int i = 0; i < 3; i++) {
            ChatAdapter.Holder holder = adapter.onCreateViewHolder(list, adapter.getItemViewType(i));
            adapter.onBindViewHolder(holder, i);
            check(adapter.messageIdAt(i) == null, "Outbox rows cannot advance a read receipt");
            View retry = holder.itemView.findViewById(R.id.retry);
            View discard = holder.itemView.findViewById(R.id.discard);
            check(retry != null && discard != null, "Queued row must expose actions");
            check((retry.getVisibility() == View.VISIBLE) == (i == 2), "Only failed sends can retry");
            check((discard.getVisibility() == View.VISIBLE) == (i != 1), "Sending cannot be discarded");
            adapter.onViewRecycled(holder);
        }
    }

    // Exercise the same distance on the same list, without fling velocity or emulator GPU noise.
    private static void checkReverseScroll(Instrumentation device, RecyclerView list,
                                           LinearLayoutManager layout, List<ChatAdapter.Row> rows, int width) {
        int[] recycled = {0};
        RecyclerView.RecyclerListener listener = holder -> recycled[0]++;
        list.addRecyclerListener(listener);
        int step = width / 12;
        int[] limits = {8, ChatFragment.cachedRows(rows, false)};
        for (int mode : new int[]{0, 1, 1, 0}) {
            Bundle timings = new Bundle();
            list.setItemViewCacheSize(limits[mode]);
            long[] elapsed = new long[3];
            int[] evictions = new int[3];
            for (int trial = -1; trial < elapsed.length; trial++) {
                recycled[0] = 0;
                long start = SystemClock.elapsedRealtimeNanos();
                for (int j = 0; j < 42; j++) list.scrollBy(0, step);
                for (int j = 0; j < 42; j++) list.scrollBy(0, -step);
                long duration = SystemClock.elapsedRealtimeNanos() - start;
                check(layout.findFirstVisibleItemPosition() == 0, "Reverse scroll anchor");
                if (trial < 0) continue;
                elapsed[trial] = duration;
                evictions[trial] = recycled[0];
            }
            timings.putString("reverse_ns_" + limits[mode], java.util.Arrays.toString(elapsed));
            timings.putString("recycled_" + limits[mode], java.util.Arrays.toString(evictions));
            device.sendStatus(0, timings);
        }
        list.removeRecyclerListener(listener);
    }

    private static void checkCacheLimits(List<ChatAdapter.Row> rows) {
        check(ChatFragment.cachedRows(rows, false) == 16, "Text timeline cache is bounded");
        check(ChatFragment.cachedRows(rows, true) == 8, "Keep low-RAM budget");
        check(ChatFragment.cachedRows(rows.subList(0, 5), false) == 8, "Short timeline");
        List<ChatAdapter.Row> mixed = new java.util.ArrayList<>(rows);
        mixed.add(new ChatAdapter.Row("room", "room", "", false, "id", null));
        check(ChatFragment.cachedRows(mixed, false) == 8, "Room previews");
        ChatAdapter.Row file = new ChatAdapter.Row("file", "file", "", false, null, null);
        file.attachment = new Message();
        mixed.set(mixed.size() - 1, file);
        check(ChatFragment.cachedRows(mixed, false) == 8, "Do not retain more attachment views");
    }

    private static void checkTextRows(Instrumentation device, RecyclerView list, ChatAdapter adapter,
                                      List<ChatAdapter.Row> rows) {
        // Exercise actual creation and reuse separately from rows() and the GPU frame counters.
        int type = adapter.getItemViewType(1);
        check(type == adapter.getItemViewType(3), "Both directions use the same text pool");
        long[] creation = new long[15];
        long[] binding = new long[15];
        for (int i = -3; i < creation.length; i++) {
            long start = SystemClock.elapsedRealtimeNanos();
            ChatAdapter.Holder holder = adapter.onCreateViewHolder(list, type);
            long created = SystemClock.elapsedRealtimeNanos();
            adapter.onBindViewHolder(holder, 1);
            long bound = SystemClock.elapsedRealtimeNanos();
            if (i >= 0) {
                creation[i] = created - start;
                binding[i] = bound - created;
            }
            TextView body = holder.itemView.findViewById(R.id.message_body);
            TextView meta = holder.itemView.findViewById(R.id.message_meta);
            check(rows.get(1).body.contentEquals(body.getText()), "Incoming text");
            adapter.onBindViewHolder(holder, 3);
            check(rows.get(3).body.contentEquals(body.getText())
                    && rows.get(3).meta.contentEquals(meta.getText()), "Recycled outgoing text and time");
            adapter.onViewRecycled(holder);
        }
        ChatAdapter.Holder plain = adapter.onCreateViewHolder(list, type);
        check("1".equals(adapter.messageIdAt(1)), "Read receipt uses the server message ID");
        adapter.onBindViewHolder(plain, 1);
        check(plain.itemView.findViewById(R.id.room_avatar) == null
                && plain.itemView.findViewById(R.id.retry) == null, "No unused controls in plain messages");
        check(adapter.getItemViewType(0) != type && adapter.getItemViewType(60) != type,
                "Headers require a full row");
        TextView body = plain.itemView.findViewById(R.id.message_body);
        adapter.onBindViewHolder(plain, 2);
        check(body.getUrls().length == 1, "Text link");
        adapter.onBindViewHolder(plain, 3);
        check(body.getUrls().length == 0 && !body.isClickable(), "No stale link after recycling");
        adapter.onViewRecycled(plain);
        Bundle timing = new Bundle();
        timing.putString("create_text_ns", java.util.Arrays.toString(creation));
        timing.putString("bind_text_ns", java.util.Arrays.toString(binding));
        device.sendStatus(0, timing);
    }

    private static void checkUpdates(Instrumentation device, Context context, ChatViewModel model,
                                     ChatAdapter adapter, List<ChatAdapter.Row> rows) {
        // Report timings only. A slow host should never turn a correctness check into a failure.
        long[] samples = new long[9];
        for (int i = -2; i < samples.length; i++) {
            long start = SystemClock.elapsedRealtimeNanos();
            List<ChatAdapter.Row> refreshed = adapter.rows(context);
            long elapsed = SystemClock.elapsedRealtimeNanos() - start;
            if (i >= 0) samples[i] = elapsed;
            check(refreshed.size() == rows.size(), "Refresh count");
            for (int j = 0; j < rows.size(); j++) {
                check(rows.get(j).meta.equals(refreshed.get(j).meta), "Refresh time");
            }
        }
        Bundle timing = new Bundle();
        timing.putString("rows120_ns", java.util.Arrays.toString(samples));
        device.sendStatus(0, timing);

        checkTextReuse(context, model, adapter, rows);

        // A prepended history page shifts every position in the displayed list.
        Message earlier = new Message();
        earlier.id = earlier.clientMessageId = "history";
        earlier.createdAt = "2024-12-24T00:00:00Z";
        earlier.senderId = earlier.senderName = "other";
        earlier.body = "History";
        model.timeline.accept(earlier, model.user);
        List<ChatAdapter.Row> shifted = adapter.rows(context);
        check(shifted.size() == 121 && shifted.get(0).day != null && shifted.get(1).day != null,
                "History dates");
        for (int i = 0; i < rows.size(); i++) {
            check(rows.get(i).meta.equals(shifted.get(i + 1).meta), "History time");
        }
    }

    private static void checkTextReuse(Context context, ChatViewModel model, ChatAdapter adapter,
                                       List<ChatAdapter.Row> rows) {
        List<ChatAdapter.Row> same = adapter.rows(context);
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).day == null) check(same.get(i) == rows.get(i), "Stable text row");
        }
        Message[] messages = model.timeline.sent.values().toArray(new Message[0]);
        Message second = messages[1];
        String originalBody = second.body;
        second.body = "Edited";
        List<ChatAdapter.Row> changed = adapter.rows(context);
        check("Edited".equals(changed.get(1).body) && originalBody.equals(rows.get(1).body),
                "The submitted list must not be mutated");
        second.body = originalBody;
        String author = second.senderId;
        second.senderId = model.user;
        changed = adapter.rows(context);
        check(changed.get(1).mine && !changed.get(2).grouped && changed.get(2).sender != null,
                "Sender changes must also update the next bubble");
        second.senderId = author;
        model.groupRoom = false;
        check(adapter.rows(context).get(6).sender == null, "No group label in direct chat");
        model.groupRoom = true;
        String timestamp = second.createdAt;
        second.createdAt = messages[0].createdAt;
        check(adapter.rows(context).get(1).meta.equals(rows.get(0).meta), "Changed timestamp");
        second.createdAt = timestamp;
    }

    private static void checkName(Context context, RecyclerView parent, int width, int layout, int id, String name) {
        View row = LayoutInflater.from(context).inflate(layout, parent, false);
        TextView field = row.findViewById(id);
        field.setText(name);
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        row.layout(0, 0, width, row.getMeasuredHeight());
        wrapped(field);
    }

    private static void wrapped(TextView field) {
        int lines = field.getLineCount();
        check(lines > 1 && field.getLayout().getEllipsisCount(lines - 1) == 0
                && field.getLayout().getLineEnd(lines - 1) == field.length(), "Clipped text " + field.getId());
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
