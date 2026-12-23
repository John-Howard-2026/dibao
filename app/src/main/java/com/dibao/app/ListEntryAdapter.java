package com.dibao.app;

import android.content.Context;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.List;

/** 历史记录、下载列表共用的两行式条目适配器 */
public class ListEntryAdapter extends BaseAdapter {

    private final Context context;
    private final List<ListEntry> entries;

    public ListEntryAdapter(Context context, List<ListEntry> entries) {
        this.context = context;
        this.entries = entries;
    }

    @Override
    public int getCount() { return entries.size(); }

    @Override
    public Object getItem(int position) { return entries.get(position); }

    @Override
    public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder holder;
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_list_entry, parent, false);
            holder = new ViewHolder();
            holder.title = convertView.findViewById(R.id.entryTitle);
            holder.subtitle = convertView.findViewById(R.id.entrySubtitle);
            holder.extra = convertView.findViewById(R.id.entryExtra);
            convertView.setTag(holder);
        } else {
            holder = (ViewHolder) convertView.getTag();
        }

        ListEntry entry = entries.get(position);
        holder.title.setText(entry.title);
        setText(holder.subtitle, entry.subtitle);
        setText(holder.extra, entry.extra);
        return convertView;
    }

    private void setText(TextView view, String text) {
        if (TextUtils.isEmpty(text)) {
            view.setVisibility(View.GONE);
        } else {
            view.setVisibility(View.VISIBLE);
            view.setText(text);
        }
    }

    static class ViewHolder {
        TextView title;
        TextView subtitle;
        TextView extra;
    }
}
