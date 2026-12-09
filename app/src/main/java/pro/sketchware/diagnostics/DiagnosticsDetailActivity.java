package pro.sketchware.diagnostics;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;

import pro.sketchware.R;

public class DiagnosticsDetailActivity extends com.besome.sketch.lib.base.BaseAppCompatActivity {

    private static final String EXTRA_ID = "diagnostics_detail_id";
    private String entryId;
    private TextView text;

    public static void start(Context context, String entryId) {
        Intent intent = new Intent(context, DiagnosticsDetailActivity.class);
        intent.putExtra(EXTRA_ID, entryId);
        if (!(context instanceof Activity)) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        context.startActivity(intent);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diagnostic_detail);
        entryId = getIntent().getStringExtra(EXTRA_ID);
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationIcon(R.drawable.ic_mtrl_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        text = findViewById(R.id.detail_text);
        findViewById(R.id.btn_detail_copy).setOnClickListener(v ->
                Diagnostics.copyEntry(this, entryId));
        findViewById(R.id.btn_detail_share).setOnClickListener(v ->
                Diagnostics.shareEntry(this, entryId));
        render();
    }

    @Override
    public void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        DiagnosticEntry entry = Diagnostics.getEntry(entryId);
        if (entry == null) {
            text.setText(R.string.diagnostics_no_entries);
            return;
        }
        text.setText(Diagnostics.buildReport(entry));
    }
}
