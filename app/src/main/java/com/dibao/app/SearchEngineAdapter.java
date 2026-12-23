package com.dibao.app;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.List;

public class SearchEngineAdapter extends BaseAdapter {

    private final Context context;
    private final List<SearchEngine> engines;

    public SearchEngineAdapter(Context context, List<SearchEngine> engines) {
        this.context = context;
        this.engines = engines;
    }

    @Override
    public int getCount() { return engines.size(); }

    @Override
    public Object getItem(int position) { return engines.get(position); }

    @Override
    public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_search_engine, parent, false);
            holder = new ViewHolder();
            holder.name = convertView.findViewById(R.id.engineName);
            holder.badge = convertView.findViewById(R.id.engineDefaultBadge);
            holder.url = convertView.findViewById(R.id.engineUrl);
            holder.keyword = convertView.findViewById(R.id.engineKeyword);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        SearchEngine engine = engines.get(position);
        holder.name.setText(engine.getName());
        holder.badge.setVisibility(engine.isDefault() ? View.VISIBLE : View.GONE);
        holder.url.setText(engine.getUrlTemplate());

        if (TextUtils.isEmpty(engine.getKeyword())) {
            holder.keyword.setVisibility(View.GONE);
        } else {
            holder.keyword.setVisibility(View.VISIBLE);
            holder.keyword.setText("快捷关键词：" + engine.getKeyword());
        }
        return convertView;
    }

    static class ViewHolder {
        TextView name;
        TextView badge;
        TextView url;
        TextView keyword;
    }
}
