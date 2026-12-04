package com.cnc.calculator.revisor.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.model.DiffLine;

public class DiffAdapter extends BaseAdapter {

    private final List<DiffLine> items = new ArrayList<>();

    public void setItems(List<DiffLine> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public DiffLine getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        Context ctx = parent.getContext();
        VH h;
        if (convertView == null) {
            convertView = LayoutInflater.from(ctx).inflate(R.layout.rev_item_diff_line, parent, false);
            h = new VH(convertView);
            convertView.setTag(h);
        } else {
            h = (VH) convertView.getTag();
        }

        DiffLine line = items.get(position);
        h.tvText.setText(line.text);
        if (line.type == DiffLine.Type.ADDED) {
            h.root.setBackgroundColor(ctx.getColor(R.color.rev_diff_add_bg));
            h.tvMarker.setText("+");
            h.tvMarker.setTextColor(ctx.getColor(R.color.rev_accent_green));
            h.tvLineNum.setText("B:" + line.lineB);
        } else if (line.type == DiffLine.Type.REMOVED) {
            h.root.setBackgroundColor(ctx.getColor(R.color.rev_diff_del_bg));
            h.tvMarker.setText("-");
            h.tvMarker.setTextColor(ctx.getColor(R.color.rev_accent_red));
            h.tvLineNum.setText("A:" + line.lineA);
        } else {
            h.root.setBackgroundColor(ctx.getColor(R.color.rev_bg_primary));
            h.tvMarker.setText(" ");
            h.tvMarker.setTextColor(ctx.getColor(R.color.rev_text_muted));
            h.tvLineNum.setText(String.valueOf(line.lineA));
        }

        return convertView;
    }

    static class VH {
        final LinearLayout root;
        final TextView tvMarker;
        final TextView tvLineNum;
        final TextView tvText;

        VH(View v) {
            root = v.findViewById(R.id.rev_rowDiffRoot);
            tvMarker = v.findViewById(R.id.rev_tvDiffMarker);
            tvLineNum = v.findViewById(R.id.rev_tvDiffLineNum);
            tvText = v.findViewById(R.id.rev_tvDiffText);
        }
    }
}
