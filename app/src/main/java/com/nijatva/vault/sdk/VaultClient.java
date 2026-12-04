package com.nijatva.vault.sdk;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The client half of the Nijatva Vault SDK: drop this file into any Nijatva app.
 *
 * <p>It talks to Nijatva Vault over a ContentProvider, so the app never holds the
 * master key and never touches an encrypted file. Everything it needs is the
 * signature permission, which only apps signed with the suite key can request.
 *
 * <pre>
 *   if (VaultClient.isConnected(context)) {
 *       Uri slot = VaultClient.reserve(context, "IMG_0421.jpg", "image/jpeg");
 *       try (OutputStream out = VaultClient.openOut(context, slot)) {
 *           Files.copy(source, out);        // sealed as it streams in
 *       }
 *   }
 * </pre>
 *
 * <p>Nothing here works while the vault is locked: {@link #list} comes back empty and
 * {@link #openOut} throws. Call {@link #ping} to find out which state it is in, and
 * ask the user to open Nijatva Vault first.
 */
public final class VaultClient {

    public static final String AUTHORITY = "com.nijatva.vault.provider";
    public static final String PERMISSION = "com.nijatva.vault.permission.ACCESS_VAULT";
    public static final String PACKAGE = "com.nijatva.vault";

    public static final Uri ITEMS = Uri.parse("content://" + AUTHORITY + "/items");

    private VaultClient() {
    }

    /** One row of the vault, as another app is allowed to see it. */
    public static final class Item {
        public String id;
        public String name;
        public String mime;
        public String category;
        public long size;
        public long added;

        @Override
        public String toString() {
            return name + " (" + category + ", " + size + " B)";
        }
    }

    /** True if Nijatva Vault is installed on this device. */
    public static boolean isInstalled(Context context) {
        try {
            context.getPackageManager().getPackageInfo(PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** True if this app may actually use the vault: installed, and signed with the suite key. */
    public static boolean isConnected(Context context) {
        if (!isInstalled(context)) {
            return false;
        }
        try {
            int granted = context.checkCallingOrSelfPermission(PERMISSION);
            return granted == PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Asks the vault how it is doing.
     *
     * @return keys {@code installed}, {@code unlocked}, {@code items}, {@code bytes},
     * {@code sdk_version}. An empty bundle means the vault is not installed.
     */
    public static Bundle ping(Context context) {
        try {
            Bundle reply = context.getContentResolver()
                    .call(ITEMS, "ping", null, null);
            return reply == null ? new Bundle() : reply;
        } catch (Exception e) {
            return new Bundle();
        }
    }

    /** Everything in the vault, newest first. Empty while the vault is locked. */
    public static List<Item> list(Context context) {
        return list(context, null);
    }

    /** One shelf: "photo", "video", "audio", "file" or "note". Null or "" for all. */
    public static List<Item> list(Context context, String category) {
        List<Item> items = new ArrayList<>();
        ContentResolver resolver = context.getContentResolver();
        Cursor cursor = null;
        try {
            cursor = resolver.query(ITEMS, null, category, null, null);
            if (cursor == null) {
                return items;
            }
            int idCol = cursor.getColumnIndex("_id");
            int nameCol = cursor.getColumnIndex("name");
            int mimeCol = cursor.getColumnIndex("mime");
            int catCol = cursor.getColumnIndex("category");
            int sizeCol = cursor.getColumnIndex("size");
            int addedCol = cursor.getColumnIndex("added");
            while (cursor.moveToNext()) {
                if (category != null && !category.isEmpty()
                        && !category.equals(cursor.getString(catCol))) {
                    continue;
                }
                Item item = new Item();
                item.id = cursor.getString(idCol);
                item.name = cursor.getString(nameCol);
                item.mime = cursor.getString(mimeCol);
                item.category = cursor.getString(catCol);
                item.size = cursor.getLong(sizeCol);
                item.added = cursor.getLong(addedCol);
                items.add(item);
            }
        } catch (Exception e) {
            // A locked or missing vault reads as an empty one.
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return items;
    }

    /** Reserves a slot in the vault. Write to it with {@link #openOut}. */
    public static Uri reserve(Context context, String name, String mime) {
        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("mime", mime);
        Uri uri = context.getContentResolver().insert(ITEMS, values);
        if (uri == null) {
            throw new IllegalStateException("Nijatva Vault refused the insert");
        }
        return uri;
    }

    /** Opens the write end of a reserved slot. Closing it seals the item. */
    public static OutputStream openOut(Context context, Uri slot) throws Exception {
        return context.getContentResolver().openOutputStream(slot);
    }

    /** Opens a decrypted stream for one item. */
    public static InputStream openIn(Context context, String id) throws Exception {
        Uri uri = Uri.parse("content://" + AUTHORITY + "/item/" + id);
        return context.getContentResolver().openInputStream(uri);
    }

    /** Removes an item from the vault. */
    public static boolean delete(Context context, String id) {
        Uri uri = Uri.parse("content://" + AUTHORITY + "/item/" + id);
        return context.getContentResolver().delete(uri, null, null) > 0;
    }
}
