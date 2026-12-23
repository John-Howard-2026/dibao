package com.dibao.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.List;

/** 窗口管理页：点选切换、长按关闭、右下角新建。动作通过回传 Intent 交给 MainActivity 执行。 */
public class TabsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tabs);

        ArrayList<String> titles = getIntent().getStringArrayListExtra("titles");
        ArrayList<String> urls = getIntent().getStringArrayListExtra("urls");
        int current = getIntent().getIntExtra("current", -1);
        if (titles == null) titles = new ArrayList<>();
        if (urls == null) urls = new ArrayList<>();

        List<ListEntry> entries = new ArrayList<>();
        String currentLabel = getString(R.string.tab_current);
        for (int i = 0; i < titles.size(); i++) {
            String title = titles.get(i);
            String url = i < urls.size() ? urls.get(i) : "";
            if (title == null || title.trim().isEmpty()) {
                title = url;
            }
            entries.add(new ListEntry(title, url, i == current ? currentLabel : ""));
        }

        ListView list = findViewById(R.id.tabList);
        list.setAdapter(new ListEntryAdapter(this, entries));
        list.setEmptyView(findViewById(R.id.tabEmpty));

        list.setOnItemClickListener((parent, view, position, id) -> sendAction("switch_tab", position));

        list.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmClose(position);
            return true;
        });

        findViewById(R.id.btnNavBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnNewTab).setOnClickListener(v -> {
            Intent intent = new Intent(TabsActivity.this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra("new_tab", true);
            startActivity(intent);
            finish();
        });
    }

    private void sendAction(String key, int value) {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra(key, value);
        startActivity(intent);
        finish();
    }

    private void confirmClose(int position) {
        new AlertDialog.Builder(this)
            .setMessage(R.string.tip_close_tab_confirm)
            .setPositiveButton(R.string.action_close, (dialog, which) -> sendAction("close_tab", position))
            .setNegativeButton(R.string.action_cancel, null)
            .show();
    }
}
