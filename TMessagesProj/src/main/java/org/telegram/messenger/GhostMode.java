package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.List;

public class GhostMode {

    public static final int IDX_ONLINE = 0;
    public static final int IDX_READ = 1;
    public static final int IDX_TYPING = 2;
    public static final int IDX_KEEP = 3;
    public static final int IDX_MARK = 4;

    public static final String[] TITLES = {
            "Скрыть «в сети»",
            "Не отправлять «прочитано»",
            "Не отправлять «печатает»",
            "Сохранять удалённые сообщения",
            "Помечать удалённые («удалено»)"
    };

    private static final String PREFS = "ghostmode";
    private static final String DELETED_PREFS = "ghost_deleted";
    private static final String[] KEYS = {
            "hide_online", "hide_read", "hide_typing", "keep_deleted", "mark_deleted"
    };

    private static volatile boolean loaded = false;
    private static volatile boolean[] values = {true, true, true, true, true};

    private static void load() {
        if (loaded) {
            return;
        }
        try {
            SharedPreferences p = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            boolean[] v = new boolean[KEYS.length];
            for (int i = 0; i < KEYS.length; i++) {
                v[i] = p.getBoolean(KEYS[i], true);
            }
            values = v;
            loaded = true;
        } catch (Throwable ignore) {
        }
    }

    public static boolean get(int index) {
        load();
        return values[index];
    }

    public static void set(int index, boolean value) {
        load();
        boolean[] v = values.clone();
        v[index] = value;
        values = v;
        try {
            ApplicationLoader.applicationContext
                    .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putBoolean(KEYS[index], value).apply();
        } catch (Throwable ignore) {
        }
    }

    public static boolean shouldBlock(TLObject request) {
        load();
        boolean[] v = values;
        if (v[IDX_ONLINE] && request instanceof org.telegram.tgnet.tl.TL_account.updateStatus) {
            return true;
        }
        if (v[IDX_READ] && (request instanceof TLRPC.TL_messages_readHistory
                || request instanceof TLRPC.TL_channels_readHistory
                || request instanceof TLRPC.TL_messages_readMessageContents)) {
            return true;
        }
        if (v[IDX_TYPING] && request instanceof TLRPC.TL_messages_setTyping) {
            return true;
        }
        return false;
    }

    public static boolean keepDeleted() {
        return get(IDX_KEEP);
    }

    private static SharedPreferences deletedPrefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences(DELETED_PREFS, Context.MODE_PRIVATE);
    }

    private static String mk(int account, long key, int id) {
        return account + "_" + key + "_" + id;
    }

    public static void markDeleted(int account, long key, List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        try {
            SharedPreferences.Editor e = deletedPrefs().edit();
            for (int i = 0; i < ids.size(); i++) {
                e.putBoolean(mk(account, key, ids.get(i)), true);
            }
            e.apply();
        } catch (Throwable ignore) {
        }
    }

    public static boolean isDeleted(int account, MessageObject m) {
        if (!get(IDX_MARK) || m == null || m.messageOwner == null) {
            return false;
        }
        try {
            long channelId = m.messageOwner.peer_id != null ? m.messageOwner.peer_id.channel_id : 0;
            long key = channelId != 0 ? -channelId : 0;
            return deletedPrefs().contains(mk(account, key, m.getId()));
        } catch (Throwable t) {
            return false;
        }
    }
}
