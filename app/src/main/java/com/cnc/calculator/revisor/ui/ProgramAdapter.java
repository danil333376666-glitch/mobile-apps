package com.cnc.calculator.revisor.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.storage.AppStateStore;

public class ProgramAdapter extends BaseAdapter {

    public interface OnProgramClick {
        void onClick(CncProgram program);
    }

    private final AppStateStore store;
    private final OnProgramClick listener;
    private final List<CncProgram> items = new ArrayList<>();

    public ProgramAdapter(AppStateStore store, OnProgramClick listener) {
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
        Context ctx = parent.getContext();
        VH h;
        if (convertView == null) {
            convertView = LayoutInflater.from(ctx).inflate(R.layout.rev_item_program, parent, false);
            h = new VH(convertView);
            convertView.setTag(h);
        } else {
            h = (VH) convertView.getTag();
        }

        CncProgram p = items.get(position);

        h.tvNum.setText(p.programId);
        h.tvTitle.setText(p.getDisplayTitle());
        h.tvMeta.setText(p.getCompactMeta());

        boolean marked = store.isMarkedForDeletion(p.programId);
        if (marked) {
            h.cardRoot.setBackgroundResource(R.drawable.rev_bg_card_danger);
        } else if (p.isProtected) {
            h.cardRoot.setBackgroundResource(R.drawable.rev_bg_card_protected);
        } else {
            h.cardRoot.setBackgroundResource(R.drawable.rev_bg_card);
        }

        if (p.isProtected) {
            h.tvTag.setVisibility(View.VISIBLE);
            h.tvTag.setText("ЗАЩИТА");
            h.tvTag.setBackgroundResource(R.drawable.rev_bg_chip_info);
            h.tvTag.setTextColor(ctx.getColor(R.color.rev_accent_blue));
        } else if (p.isEmpty || p.isStubBeforeM30) {
            h.tvTag.setVisibility(View.VISIBLE);
            h.tvTag.setText(p.isEmpty ? "ПУСТАЯ" : "M30 В НАЧАЛЕ");
            h.tvTag.setBackgroundResource(R.drawable.rev_bg_chip_danger);
            h.tvTag.setTextColor(ctx.getColor(R.color.rev_accent_red));
        } else if (p.isAutoLoop) {
            h.tvTag.setVisibility(View.VISIBLE);
            h.tvTag.setText("АВТОМАТ M99");
            h.tvTag.setBackgroundResource(R.drawable.rev_bg_chip_success);
            h.tvTag.setTextColor(ctx.getColor(R.color.rev_accent_green));
        } else {
            h.tvTag.setVisibility(View.GONE);
        }

        if (p.isProtected) {
            h.tvWarn.setVisibility(View.VISIBLE);
            h.tvWarn.setTextColor(ctx.getColor(R.color.rev_accent_blue));
            h.tvWarn.setText("Защита: " + p.protectedReason);
        } else if (p.tailCodeLines > 0 && !p.isStubBeforeM30) {
            h.tvWarn.setVisibility(View.VISIBLE);
            h.tvWarn.setTextColor(ctx.getColor(R.color.rev_accent_amber));
            h.tvWarn.setText("Внизу после M30 осталось " + p.tailCodeLines + " неисполняемых строк");
        } else {
            h.tvWarn.setVisibility(View.GONE);
        }

        h.cbDelete.setOnClickListener(null);
        h.cbDelete.setChecked(marked);
        h.cbDelete.setOnClickListener(v -> {
            boolean wantDelete = h.cbDelete.isChecked();
            if (wantDelete && p.isProtected) {
                h.cbDelete.setChecked(false);
                new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                        .setTitle("Программа защищена!")
                        .setMessage(p.programId + " защищена (" + p.protectedReason + "). Всё равно пометить на удаление?")
                        .setPositiveButton("Пометить", (d, w) -> store.setMarkedForDeletion(p.programId, true))
                        .setNegativeButton("Отмена", null)
                        .show();
            } else {
                store.setMarkedForDeletion(p.programId, wantDelete);
            }
        });

        convertView.setOnClickListener(v -> listener.onClick(p));
        return convertView;
    }

    static class VH {
        final LinearLayout cardRoot;
        final TextView tvNum;
        final TextView tvTag;
        final TextView tvTitle;
        final TextView tvMeta;
        final TextView tvWarn;
        final CheckBox cbDelete;

        VH(View v) {
            cardRoot = v.findViewById(R.id.rev_cardProgramRoot);
            tvNum = v.findViewById(R.id.rev_tvProgNumber);
            tvTag = v.findViewById(R.id.rev_tvProgTag);
            tvTitle = v.findViewById(R.id.rev_tvProgTitle);
            tvMeta = v.findViewById(R.id.rev_tvProgMeta);
            tvWarn = v.findViewById(R.id.rev_tvProgWarn);
            cbDelete = v.findViewById(R.id.rev_cbMarkDelete);
        }
    }
}
