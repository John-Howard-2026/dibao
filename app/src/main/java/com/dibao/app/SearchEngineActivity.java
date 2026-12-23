package com.dibao.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import java.util.List;

public class SearchEngineActivity extends Activity {

    private SearchEngineManager manager;
    private List<SearchEngine> engines;
    private SearchEngineAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search_engine);

        manager = SearchEngineManager.getInstance(this);

        findViewById(R.id.btnNavBack).setOnClickListener(v -> finish());

        ListView engineList = findViewById(R.id.engineList);
        engines = manager.getAll();
        adapter = new SearchEngineAdapter(this, engines);
        engineList.setAdapter(adapter);

        engineList.setOnItemClickListener((parent, view, position, id) -> {
            SearchEngine engine = engines.get(position);
            if (!engine.isDefault()) {
                manager.setDefault(engine);
                adapter.notifyDataSetChanged();
                Toast.makeText(SearchEngineActivity.this, R.string.tip_engine_set_default, Toast.LENGTH_SHORT).show();
            }
        });

        engineList.setOnItemLongClickListener((parent, view, position, id) -> {
            showItemActions(engines.get(position));
            return true;
        });

        findViewById(R.id.btnAddEngine).setOnClickListener(v -> showEditDialog(null));
    }

    private void reload() {
        engines.clear();
        engines.addAll(manager.getAll());
        adapter.notifyDataSetChanged();
    }

    private void showItemActions(SearchEngine engine) {
        String[] actions = {
            getString(R.string.action_set_default),
            getString(R.string.action_edit),
            getString(R.string.action_delete)
        };
        new AlertDialog.Builder(this)
            .setTitle(engine.getName())
            .setItems(actions, (dialog, which) -> {
                if (which == 0) {
                    manager.setDefault(engine);
                    adapter.notifyDataSetChanged();
                    Toast.makeText(SearchEngineActivity.this, R.string.tip_engine_set_default, Toast.LENGTH_SHORT).show();
                } else if (which == 1) {
                    showEditDialog(engine);
                } else if (manager.delete(engine)) {
                    reload();
                    Toast.makeText(SearchEngineActivity.this, R.string.tip_engine_deleted, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(SearchEngineActivity.this, R.string.tip_last_engine_cannot_delete, Toast.LENGTH_SHORT).show();
                }
            })
            .show();
    }

    private void showEditDialog(SearchEngine existing) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_search_engine, null);
        EditText etName = dialogView.findViewById(R.id.etEngineName);
        EditText etUrl = dialogView.findViewById(R.id.etEngineUrl);
        EditText etKeyword = dialogView.findViewById(R.id.etEngineKeyword);

        if (existing != null) {
            etName.setText(existing.getName());
            etUrl.setText(existing.getUrlTemplate());
            etKeyword.setText(existing.getKeyword());
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(existing == null ? R.string.engine_add_title : R.string.engine_edit_title)
            .setView(dialogView)
            .setPositiveButton(R.string.action_save, null)
            .setNegativeButton(R.string.action_cancel, null)
            .create();
        dialog.show();

        // 自行处理点击，校验不通过时不关闭弹窗
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String url = etUrl.getText().toString().trim();
            String keyword = etKeyword.getText().toString().trim();

            if (TextUtils.isEmpty(name)) {
                Toast.makeText(SearchEngineActivity.this, R.string.tip_engine_name_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            if (TextUtils.isEmpty(url)) {
                Toast.makeText(SearchEngineActivity.this, R.string.tip_engine_url_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            if (!url.contains("test")) {
                Toast.makeText(SearchEngineActivity.this, R.string.tip_engine_url_no_test, Toast.LENGTH_SHORT).show();
                return;
            }

            if (existing == null) {
                manager.add(new SearchEngine(name, url, keyword, false));
            } else {
                existing.setName(name);
                existing.setUrlTemplate(url);
                existing.setKeyword(keyword);
                manager.update(existing);
            }
            reload();
            Toast.makeText(SearchEngineActivity.this, R.string.tip_engine_saved, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
    }
}
