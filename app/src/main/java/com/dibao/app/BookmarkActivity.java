package com.dibao.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BookmarkActivity extends Activity {

    private BookmarkManager manager;
    private final List<ListEntry> entries = new ArrayList<>();
    private final List<Bookmark> bookmarks = new ArrayList<>();
    private ListEntryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bookmark);

        manager = BookmarkManager.getInstance(this);

        ListView bookmarkList = findViewById(R.id.bookmarkList);
        adapter = new ListEntryAdapter(this, entries);
        bookmarkList.setAdapter(adapter);
        bookmarkList.setEmptyView(findViewById(R.id.bookmarkEmpty));

        findViewById(R.id.btnNavBack).setOnClickListener(v -> finish());

        bookmarkList.setOnItemClickListener((parent, view, position, id) -> openUrl(bookmarks.get(position).getUrl()));

        bookmarkList.setOnItemLongClickListener((parent, view, position, id) -> {
            showItemActions(bookmarks.get(position));
            return true;
        });

        loadBookmarks();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadBookmarks();
    }

    private void loadBookmarks() {
        entries.clear();
        bookmarks.clear();
        bookmarks.addAll(manager.getAll());

        SimpleDateFormat sdf = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());
        for (Bookmark bookmark : bookmarks) {
            String title = bookmark.getTitle();
            if (title == null || title.trim().isEmpty()) title = bookmark.getUrl();
            entries.add(new ListEntry(title, bookmark.getUrl(), sdf.format(new Date(bookmark.getTime()))));
        }
        adapter.notifyDataSetChanged();
    }

    private void openUrl(String url) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("load_url", url);
        startActivity(intent);
        finish();
    }

    private void showItemActions(Bookmark bookmark) {
        String[] actions = {
            getString(R.string.action_open),
            getString(R.string.bookmark_edit_title),
            getString(R.string.action_copy_link),
            getString(R.string.action_delete)
        };
        new AlertDialog.Builder(this)
            .setTitle(bookmark.getUrl())
            .setItems(actions, (dialog, which) -> {
                if (which == 0) {
                    openUrl(bookmark.getUrl());
                } else if (which == 1) {
                    showEditTitleDialog(bookmark);
                } else if (which == 2) {
                    copyToClipboard(bookmark.getUrl());
                } else {
                    manager.remove(bookmark.getUrl());
                    loadBookmarks();
                    Toast.makeText(BookmarkActivity.this, R.string.tip_bookmark_deleted, Toast.LENGTH_SHORT).show();
                }
            })
            .show();
    }

    private void showEditTitleDialog(Bookmark bookmark) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_bookmark_title, null);
        EditText etTitle = dialogView.findViewById(R.id.etBookmarkTitle);
        etTitle.setText(bookmark.getTitle());
        etTitle.setSelection(etTitle.getText().length());

        new AlertDialog.Builder(this)
            .setTitle(R.string.bookmark_edit_title)
            .setView(dialogView)
            .setPositiveButton(R.string.action_save, (dialog, which) -> {
                manager.updateTitle(bookmark.getUrl(), etTitle.getText().toString().trim());
                loadBookmarks();
            })
            .setNegativeButton(R.string.action_cancel, null)
            .show();
    }

    private void copyToClipboard(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return;
        cm.setPrimaryClip(ClipData.newPlainText("dibao", text));
        Toast.makeText(this, R.string.tip_link_copied, Toast.LENGTH_SHORT).show();
    }
}
