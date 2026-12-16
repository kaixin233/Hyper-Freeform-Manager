package com.mcode.hyperfreeform.ui;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.TextInputEditText;
import com.mcode.hyperfreeform.R;
import com.mcode.hyperfreeform.core.HyperFreeformConfig;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 白名单选择
 */
public class AppListActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private final List<AppEntry> allApps = new ArrayList<>();
    private final List<AppEntry> visibleApps = new ArrayList<>();
    private final HashSet<String> whitelist = new HashSet<>();
    private AppAdapter adapter;

    private static final class AppEntry {
        final String pkg;
        final String label;
        final Drawable icon;

        AppEntry(String pkg, String label, Drawable icon) {
            this.pkg = pkg;
            this.label = label;
            this.icon = icon;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_list);
        prefs = getSharedPreferences(HyperFreeformConfig.PREFS_NAME, MODE_PRIVATE);

        Set<String> saved = prefs.getStringSet(HyperFreeformConfig.KEY_WHITELIST,
                Collections.<String>emptySet());
        if (saved != null) {
            whitelist.addAll(saved);
        }

        com.google.android.material.appbar.MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(view -> finish());

        RecyclerView recyclerView = findViewById(R.id.rv_apps);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new AppAdapter();
        recyclerView.setAdapter(adapter);

        TextInputEditText search = findViewById(R.id.et_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter(s == null ? "" : s.toString());
            }
        });

        loadApps();
        filter("");
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved;
        try {
            resolved = pm.queryIntentActivities(intent, 0);
        } catch (Throwable t) {
            resolved = Collections.emptyList();
        }
        for (ResolveInfo info : resolved) {
            if (info == null || info.activityInfo == null) {
                continue;
            }
            String pkg = info.activityInfo.packageName;
            CharSequence label = info.loadLabel(pm);
            Drawable icon = info.loadIcon(pm);
            allApps.add(new AppEntry(pkg, label == null ? pkg : label.toString(), icon));
        }
        Collections.sort(allApps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    private void filter(String query) {
        String keyword = query.trim().toLowerCase(Locale.getDefault());
        visibleApps.clear();
        for (AppEntry entry : allApps) {
            if (keyword.isEmpty()
                    || entry.label.toLowerCase(Locale.getDefault()).contains(keyword)
                    || entry.pkg.toLowerCase(Locale.getDefault()).contains(keyword)) {
                visibleApps.add(entry);
            }
        }
        adapter.notifyDataSetChanged();
    }

    private void toggle(AppEntry entry) {
        if (whitelist.contains(entry.pkg)) {
            whitelist.remove(entry.pkg);
        } else {
            whitelist.add(entry.pkg);
        }
        prefs.edit()
                .putStringSet(HyperFreeformConfig.KEY_WHITELIST, new HashSet<>(whitelist))
                .apply();
    }

    private final class AppAdapter extends RecyclerView.Adapter<AppHolder> {
        @NonNull
        @Override
        public AppHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_app, parent, false);
            return new AppHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull AppHolder holder, int position) {
            AppEntry entry = visibleApps.get(position);
            holder.icon.setImageDrawable(entry.icon);
            holder.label.setText(entry.label);
            holder.pkg.setText(entry.pkg);
            holder.checkBox.setChecked(whitelist.contains(entry.pkg));
            holder.itemView.setOnClickListener(view -> {
                toggle(entry);
                holder.checkBox.setChecked(whitelist.contains(entry.pkg));
            });
        }

        @Override
        public int getItemCount() {
            return visibleApps.size();
        }
    }

    static final class AppHolder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView label;
        final TextView pkg;
        final MaterialCheckBox checkBox;

        AppHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.iv_icon);
            label = itemView.findViewById(R.id.tv_label);
            pkg = itemView.findViewById(R.id.tv_package);
            checkBox = itemView.findViewById(R.id.cb_check);
        }
    }
}
