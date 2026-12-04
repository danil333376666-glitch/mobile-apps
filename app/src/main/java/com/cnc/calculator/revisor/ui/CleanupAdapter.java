package com.cnc.calculator.revisor.ui;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.storage.AppStateStore;

public class CleanupAdapter extends BaseAdapter {

    public interface OnOpenProgram {
        void onOpen(CncProgram p);
    }

    private final AppStateStore store;
    private final OnOpenProgram listener;
    private final List<CncProgram> items = new ArrayList<>();

    public CleanupAdapter(AppStateStore store, OnOpenProgram listener) {
        this.store = store;
        this.listener = listener;
    }

    public void setItems(List<CncProgram> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public CncProgram getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        VH h;
        if (convertView == null) {
            convertView = LayoutInflater.from(parent.getContext()).inflate(R.layout.rev_item_cleanup, parent, false);
            h = new VH(convertView);
            convertView.setTag(h);
        } else {
            h = (VH) convertView.getTag();
        }

        CncProgram p = items.get(position);
        boolean done = store.isDoneOnMachine(p.programId);

        h.tvNum.setText(p.programId);
        h.tvTitle.setText(p.getDisplayTitle());

        int flags = done
                ? (h.tvNum.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG)
                : (h.tvNum.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        h.tvNum.setPaintFlags(flags);
        h.tvTitle.setPaintFlags(flags);
        convertView.setAlpha(done ? 0.55f : 1.0f);

        h.cbDone.setOnClickListener(null);
        h.cbDone.setChecked(done);
        h.cbDone.setOnClickListener(v -> store.setDoneOnMachine(p.programId, h.cbDone.isChecked()));

        h.btnRemove.setOnClickListener(v -> store.setMarkedForDeletion(p.programId, false));
        convertView.setOnClickListener(v -> listener.onOpen(p));

        return convertView;
    }

    static class VH {
        final CheckBox cbDone;
        final TextView tvNum;
        final TextView tvTitle;
        final TextView btnRemove;

        VH(View v) {
            cbDone = v.findViewById(R.id.rev_cbDoneOnMachine);
            tvNum = v.findViewById(R.id.rev_tvCleanupProgNum);
            tvTitle = v.findViewById(R.id.rev_tvCleanupProgTitle);
            btnRemove = v.findViewById(R.id.rev_btnRemoveMark);
        }
    }
}
