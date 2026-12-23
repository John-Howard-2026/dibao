package com.dibao.app;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ListView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryActivity extends Activity {

    private HistoryDbHelper dbHelper;
    private final List<ListEntry> entries = new ArrayList<>();
    private final List<String> urlList = new ArrayList<>();
    private ListEntryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        ListView historyList = findViewById(R.id.historyList);
        Button clearBtn = findViewById(R.id.clearHistoryBtn);
        dbHelper = new HistoryDbHelper(this);

        adapter = new ListEntryAdapter(this, entries);
        historyList.setAdapter(adapter);
        historyList.setEmptyView(findViewById(R.id.historyEmpty));

        loadHistory();

        findViewById(R.id.btnNavBack).setOnClickListener(v -> finish());

        // 点击历史记录回到主页并加载
        historyList.setOnItemClickListener((parent, view, position, id) -> {
            Intent intent = new Intent(HistoryActivity.this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra("load_url", urlList.get(position));
            startActivity(intent);
            finish();
        });

        clearBtn.setOnClickListener(v -> {
            dbHelper.clearAll();
            loadHistory();
            Toast.makeText(HistoryActivity.this, R.string.tip_history_cleared, Toast.LENGTH_SHORT).show();
        });
    }

    private void loadHistory() {
        entries.clear();
        urlList.clear();
        SimpleDateFormat sdf = new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault());

        try (Cursor cursor = dbHelper.getAllHistory()) {
            if (cursor != null && cursor.moveToFirst()) {
                do {
                    String url = cursor.getString(cursor.getColumnIndex("url"));
                    String title = cursor.getString(cursor.getColumnIndex("title"));
                    long time = cursor.getLong(cursor.getColumnIndex("time"));

                    if (title == null || title.trim().isEmpty()) title = url;
                    entries.add(new ListEntry(title, url, sdf.format(new Date(time))));
                    urlList.add(url);
                } while (cursor.moveToNext());
            }
        }
        adapter.notifyDataSetChanged();
    }
}
