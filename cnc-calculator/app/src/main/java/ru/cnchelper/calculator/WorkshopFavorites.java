package ru.cnchelper.calculator;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Menu;
import android.view.View;
import android.widget.PopupMenu;

import java.util.LinkedHashSet;
import java.util.Set;

final class WorkshopFavorites {
    private static final String KEY = "workshopFavorites";
    private final SharedPreferences preferences;

    WorkshopFavorites(Context context) {
        preferences = context.getSharedPreferences("calculator", Context.MODE_PRIVATE);
    }

    Set<String> entries() {
        return new LinkedHashSet<>(preferences.getStringSet(KEY, java.util.Collections.emptySet()));
    }

    boolean contains(String id) { return entries().contains(id); }

    void attach(View view, String id, Runnable changed) {
        view.setOnLongClickListener(anchor -> {
            MainActivity.tick(anchor);
            boolean saved = contains(id);
            PopupMenu popup = new PopupMenu(anchor.getContext(), anchor);
            popup.getMenu().add(Menu.NONE, 1, Menu.NONE,
                    saved ? "Удалить из избранного" : "Добавить в избранное");
            popup.setOnMenuItemClickListener(item -> {
                Set<String> updated = entries();
                if (saved) updated.remove(id);
                else updated.add(id);
                preferences.edit().putStringSet(KEY, updated).apply();
                if (changed != null) changed.run();
                return true;
            });
            popup.show();
            return true;
        });
    }
}
