package com.cnc.calculator.revisor.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import com.cnc.calculator.R;
import com.cnc.calculator.revisor.model.AuditFinding;
import com.cnc.calculator.revisor.model.CncProgram;
import com.cnc.calculator.revisor.storage.AppStateStore;

public class AuditAdapter extends BaseAdapter {

    public interface Callbacks {
        void onOpenProgram(CncProgram program);
        void onComparePrograms(CncProgram a, CncProgram b);
    }

    private final AppStateStore store;
    private final Callbacks callbacks;
    private final List<AuditFinding> items = new ArrayList<>();

    public AuditAdapter(AppStateStore store, Callbacks callbacks) {
        this.store = store;
        this.callbacks = callbacks;
    }

    public void setItems(List<AuditFinding> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public AuditFinding getItem(int position) {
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
            convertView = LayoutInflater.from(ctx).inflate(R.layout.rev_item_audit_finding, parent, false);
            h = new VH(convertView);
            convertView.setTag(h);
        } else {
            h = (VH) convertView.getTag();
        }

        AuditFinding f = items.get(position);

        h.tvBadge.setText(f.getBadgeText());
        h.tvTitle.setText(f.title);
        h.tvReason.setText(f.reason);
        h.tvCount.setText(f.programs.size() + " прогр.");

        if (f.similarityPercent >= 0) {
            h.tvSim.setVisibility(View.VISIBLE);
            h.tvSim.setText("Схожесть: " + f.similarityPercent + "%");
        } else {
            h.tvSim.setVisibility(View.GONE);
        }

        switch (f.category) {
            case EMPTY_OR_STUB:
            case EXACT_CODE_DUP:
                h.cardRoot.setBackgroundResource(R.drawable.rev_bg_card_danger);
                h.tvBadge.setBackgroundResource(R.drawable.rev_bg_chip_danger);
                h.tvBadge.setTextColor(ctx.getColor(R.color.rev_accent_red));
                break;
            case SAME_PART_DUP:
            case TYPO_OR_GEOMETRY_DUP:
                h.cardRoot.setBackgroundResource(R.drawable.rev_bg_card_warning);
                h.tvBadge.setBackgroundResource(R.drawable.rev_bg_chip_accent);
                h.tvBadge.setTextColor(ctx.getColor(R.color.rev_accent_amber));
                break;
            case FALSE_DUP_WARNING:
            case PROTECTED_INFO:
                h.cardRoot.setBackgroundResource(R.drawable.rev_bg_card_protected);
                h.tvBadge.setBackgroundResource(R.drawable.rev_bg_chip_info);
                h.tvBadge.setTextColor(ctx.getColor(R.color.rev_accent_blue));
                break;
            default:
                h.cardRoot.setBackgroundResource(R.drawable.rev_bg_card);
                h.tvBadge.setBackgroundResource(R.drawable.rev_bg_chip_neutral);
                h.tvBadge.setTextColor(ctx.getColor(R.color.rev_text_secondary));
                break;
        }

        h.layoutPrograms.removeAllViews();
        for (CncProgram p : f.programs) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.rev_bg_chip_neutral);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = dp(ctx, 5);
            row.setLayoutParams(rlp);
            row.setPadding(dp(ctx, 8), dp(ctx, 6), dp(ctx, 6), dp(ctx, 6));

            LinearLayout infoCol = new LinearLayout(ctx);
            infoCol.setOrientation(LinearLayout.VERTICAL);
            infoCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvLine1 = new TextView(ctx);
            String lockPrefix = p.isProtected ? "[ЗАЩИТА] " : "";
            String recSuffix = f.recommendedDeleteIds.contains(p.programId) ? "  [реком. удалить]" : "";
            tvLine1.setText(lockPrefix + p.programId + " " + p.getDisplayTitle() + recSuffix);
            tvLine1.setTextColor(ctx.getColor(R.color.rev_text_primary));
            tvLine1.setTextSize(12f);
            tvLine1.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            infoCol.addView(tvLine1);

            TextView tvLine2 = new TextView(ctx);
            tvLine2.setText(p.isProtected
                    ? ("Защита: " + p.protectedReason)
                    : (p.getCompactMeta() + " | " + p.getDimensionsSummary()));
            tvLine2.setTextColor(ctx.getColor(p.isProtected ? R.color.rev_accent_blue : R.color.rev_text_secondary));
            tvLine2.setTextSize(10.5f);
            infoCol.addView(tvLine2);

            infoCol.setOnClickListener(v -> callbacks.onOpenProgram(p));
            row.addView(infoCol);

            CheckBox cb = new CheckBox(ctx);
            cb.setButtonTintList(ctx.getColorStateList(R.color.rev_accent_red));
            cb.setChecked(store.isMarkedForDeletion(p.programId));
            cb.setOnClickListener(v -> {
                boolean target = cb.isChecked();
                if (target && p.isProtected) {
                    cb.setChecked(false);
                    new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                            .setTitle("Программа защищена!")
                            .setMessage(p.programId + " защищена (" + p.protectedReason + "). Вы уверены, что хотите пометить её на удаление?")
                            .setPositiveButton("Да, пометить", (dlg, w) -> store.setMarkedForDeletion(p.programId, true))
                            .setNegativeButton("Отмена", null)
                            .show();
                } else {
                    store.setMarkedForDeletion(p.programId, target);
                }
            });
            row.addView(cb);

            h.layoutPrograms.addView(row);
        }

        if (f.programs.size() >= 2 && f.category != AuditFinding.Category.PROTECTED_INFO) {
            h.layoutActions.setVisibility(View.VISIBLE);
            h.btnCompare.setOnClickListener(v -> {
                if (f.programs.size() == 2) {
                    callbacks.onComparePrograms(f.programs.get(0), f.programs.get(1));
                } else {
                    showPairPickerDialog(ctx, f.programs);
                }
            });
        } else {
            h.layoutActions.setVisibility(View.GONE);
        }

        return convertView;
    }

    private void showPairPickerDialog(Context ctx, List<CncProgram> list) {
        String[] labels = new String[list.size() - 1];
        CncProgram base = list.get(0);
        for (int i = 1; i < list.size(); i++) {
            labels[i - 1] = base.programId + " ↔ " + list.get(i).programId + " (" + list.get(i).getDisplayTitle() + ")";
        }
        new AlertDialog.Builder(ctx, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Выберите пару для сравнения")
                .setItems(labels, (d, which) -> callbacks.onComparePrograms(base, list.get(which + 1)))
                .show();
    }

    private int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    static class VH {
        final LinearLayout cardRoot;
        final TextView tvBadge;
        final TextView tvSim;
        final TextView tvCount;
        final TextView tvTitle;
        final TextView tvReason;
        final LinearLayout layoutPrograms;
        final LinearLayout layoutActions;
        final Button btnCompare;

        VH(View v) {
            cardRoot = v.findViewById(R.id.rev_cardFindingRoot);
            tvBadge = v.findViewById(R.id.rev_tvFindingBadge);
            tvSim = v.findViewById(R.id.rev_tvFindingSimilarity);
            tvCount = v.findViewById(R.id.rev_tvFindingCount);
            tvTitle = v.findViewById(R.id.rev_tvFindingTitle);
            tvReason = v.findViewById(R.id.rev_tvFindingReason);
            layoutPrograms = v.findViewById(R.id.rev_layoutFindingPrograms);
            layoutActions = v.findViewById(R.id.rev_layoutFindingActions);
            btnCompare = v.findViewById(R.id.rev_btnFindingCompare);
        }
    }
}
