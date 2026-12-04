package com.cnc.calculator.revisor.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.model.MachineComparison;

public class MachineCompareAdapter extends BaseAdapter {

    public interface OnDiffClick {
        void onDiff(MachineComparison.Entry entry);
    }

    private final OnDiffClick listener;
    private final List<MachineComparison.Entry> items = new ArrayList<>();

    public MachineCompareAdapter(OnDiffClick listener) {
        this.listener = listener;
    }

    public void setItems(List<MachineComparison.Entry> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public MachineComparison.Entry getItem(int position) {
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
            convertView = LayoutInflater.from(ctx).inflate(R.layout.rev_item_machine_compare, parent, false);
            h = new VH(convertView);
            convertView.setTag(h);
        } else {
            h = (VH) convertView.getTag();
        }

        MachineComparison.Entry e = items.get(position);

        switch (e.status) {
            case CONFLICT_SAME_O_DIFF_CODE:
                h.tvStatus.setText("КОНФЛИКТ O-НОМЕРА (РАЗНЫЙ КОД)");
                h.tvStatus.setBackgroundResource(R.drawable.rev_bg_chip_danger);
                h.tvStatus.setTextColor(ctx.getColor(R.color.rev_accent_red));
                break;
            case IDENTICAL_SAME_O:
                h.tvStatus.setText("100% ОДИНАКОВЫЕ");
                h.tvStatus.setBackgroundResource(R.drawable.rev_bg_chip_success);
                h.tvStatus.setTextColor(ctx.getColor(R.color.rev_accent_green));
                break;
            case SAME_PART_DIFF_O:
                h.tvStatus.setText("ОДНА ДЕТАЛЬ (РАЗНЫЕ O-НОМЕРА)");
                h.tvStatus.setBackgroundResource(R.drawable.rev_bg_chip_accent);
                h.tvStatus.setTextColor(ctx.getColor(R.color.rev_accent_amber));
                break;
            case ONLY_IN_MACHINE_1:
                h.tvStatus.setText("ТОЛЬКО СТАНОК 1");
                h.tvStatus.setBackgroundResource(R.drawable.rev_bg_chip_neutral);
                h.tvStatus.setTextColor(ctx.getColor(R.color.rev_text_secondary));
                break;
            case ONLY_IN_MACHINE_2:
                h.tvStatus.setText("ТОЛЬКО СТАНОК 2");
                h.tvStatus.setBackgroundResource(R.drawable.rev_bg_chip_info);
                h.tvStatus.setTextColor(ctx.getColor(R.color.rev_accent_blue));
                break;
        }

        h.tvSim.setText(e.similarity >= 0 ? ("Схожесть: " + e.similarity + "%") : "");
        h.tvLeft.setText(e.left != null
                ? ("Ст.1: " + e.left.programId + " " + e.left.getDisplayTitle())
                : "Ст.1: — отсутствует");
        h.tvRight.setText(e.right != null
                ? ("Ст.2: " + e.right.programId + " " + e.right.getDisplayTitle())
                : "Ст.2: — отсутствует");

        if (e.left != null && e.right != null) {
            h.btnDiff.setVisibility(View.VISIBLE);
            h.btnDiff.setOnClickListener(v -> listener.onDiff(e));
        } else {
            h.btnDiff.setVisibility(View.GONE);
        }

        return convertView;
    }

    static class VH {
        final TextView tvStatus;
        final TextView tvSim;
        final TextView tvLeft;
        final TextView tvRight;
        final Button btnDiff;

        VH(View v) {
            tvStatus = v.findViewById(R.id.rev_tvCompStatus);
            tvSim = v.findViewById(R.id.rev_tvCompSim);
            tvLeft = v.findViewById(R.id.rev_tvCompLeft);
            tvRight = v.findViewById(R.id.rev_tvCompRight);
            btnDiff = v.findViewById(R.id.rev_btnCompDiff);
        }
    }
}
