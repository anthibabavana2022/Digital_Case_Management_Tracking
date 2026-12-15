package com.dcms.app.ui.admin.fragments;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.dcms.app.R;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AdminReportsFragment extends Fragment {
    private FirebaseFirestore firestore;
    private BarChart chart;
    private final int[] counts = new int[4];
    private final ArrayList<ListenerRegistration> listeners = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin_reports, container, false);
    }

    @Override
    public void onViewCreated(
            @NonNull View view,
            @Nullable Bundle savedInstanceState) {
        firestore = FirebaseFirestore.getInstance();
        chart = view.findViewById(R.id.reportsChart);
        configureChart();
        listenCount("users", 0);
        listenCount("advocates", 1);
        listenCount("cases", 2);
        listenCount("hearings", 3);

        view.findViewById(R.id.buttonExportPdf).setOnClickListener(
                button -> exportPdf());
        view.findViewById(R.id.buttonAnnouncement).setOnClickListener(
                button -> showAnnouncementDialog());
    }

    private void configureChart() {
        chart.getDescription().setEnabled(false);
        chart.getLegend().setEnabled(false);
        chart.setFitBars(true);
        chart.getAxisRight().setEnabled(false);
        chart.getAxisLeft().setAxisMinimum(0f);
        chart.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        chart.getXAxis().setGranularity(1f);
        chart.getXAxis().setDrawGridLines(false);
        chart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(
                new String[]{"Users", "Advocates", "Cases", "Hearings"}));
        updateChart();
    }

    private void listenCount(String collection, int index) {
        ListenerRegistration listener = firestore.collection(collection)
                .addSnapshotListener((snapshot, error) -> {
                    if (error == null) {
                        counts[index] = snapshot == null ? 0 : snapshot.size();
                        updateChart();
                    }
                });
        listeners.add(listener);
    }

    private void updateChart() {
        ArrayList<BarEntry> entries = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            entries.add(new BarEntry(i, counts[i]));
        }
        BarDataSet dataSet = new BarDataSet(entries, "Records");
        dataSet.setColor(getResources().getColor(R.color.primary, null));
        dataSet.setValueTextColor(getResources().getColor(R.color.on_surface, null));
        BarData data = new BarData(dataSet);
        data.setBarWidth(0.55f);
        chart.setData(data);
        chart.invalidate();
    }

    private void showAnnouncementDialog() {
        View view = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_admin_announcement, null);
        EditText titleInput = view.findViewById(R.id.inputAnnouncementTitle);
        EditText messageInput = view.findViewById(R.id.inputAnnouncementMessage);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.announcement)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.publish, (dialog, which) -> {
                    String title = titleInput.getText().toString().trim();
                    String message = messageInput.getText().toString().trim();
                    if (title.isEmpty() || message.isEmpty()) {
                        titleInput.setError(title.isEmpty()
                                ? getString(R.string.error_name_required)
                                : null);
                        messageInput.setError(message.isEmpty()
                                ? getString(R.string.error_profile)
                                : null);
                        return;
                    }
                    publishAnnouncement(title, message);
                })
                .show();
    }

    private void publishAnnouncement(String title, String message) {
        firestore.collection("users")
                .get()
                .addOnSuccessListener(snapshot -> {
                    Timestamp now = Timestamp.now();
                    com.google.firebase.firestore.WriteBatch batch =
                            firestore.batch();

                    for (com.google.firebase.firestore.DocumentSnapshot user :
                            snapshot.getDocuments()) {
                        String notificationId =
                                firestore.collection("notifications").document().getId();
                        Map<String, Object> notification = new HashMap<>();
                        notification.put("notificationId", notificationId);
                        notification.put("recipientId", user.getId());
                        notification.put("type", "announcement");
                        notification.put("title", title);
                        notification.put("message", message);
                        notification.put("caseId", "");
                        notification.put("relatedDocumentId", "");
                        notification.put("isRead", false);
                        notification.put("createdAt", now);
                        batch.set(
                                firestore.collection("notifications")
                                        .document(notificationId),
                                notification);
                    }

                    batch.commit()
                            .addOnSuccessListener(unused -> Toast.makeText(
                                    requireContext(),
                                    R.string.announcement_published,
                                    Toast.LENGTH_SHORT).show())
                            .addOnFailureListener(error -> Toast.makeText(
                                    requireContext(),
                                    R.string.announcement_error,
                                    Toast.LENGTH_SHORT).show());
                })
                .addOnFailureListener(error -> Toast.makeText(
                        requireContext(),
                        R.string.announcement_error,
                        Toast.LENGTH_SHORT).show());
    }

    private void exportPdf() {
        PdfDocument document = new PdfDocument();
        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(
                595, 842, 1).create();
        PdfDocument.Page page = document.startPage(pageInfo);
        Canvas canvas = page.getCanvas();
        Paint paint = new Paint();
        paint.setColor(getResources().getColor(R.color.primary, null));
        paint.setTextSize(24f);
        canvas.drawText("Digital Case Management Report", 40, 60, paint);

        paint.setTextSize(16f);
        paint.setColor(getResources().getColor(R.color.on_surface, null));
        String date = new SimpleDateFormat(
                "yyyy-MM-dd HH:mm",
                Locale.getDefault()).format(new Date());
        canvas.drawText("Generated: " + date, 40, 100, paint);
        canvas.drawText("Users: " + counts[0], 40, 150, paint);
        canvas.drawText("Advocates: " + counts[1], 40, 180, paint);
        canvas.drawText("Cases: " + counts[2], 40, 210, paint);
        canvas.drawText("Hearings: " + counts[3], 40, 240, paint);
        document.finishPage(page);

        ContentResolver resolver = requireContext().getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME,
                "dcms_report_" + System.currentTimeMillis() + ".pdf");
        values.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS);
        }

        Uri uri = resolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                values);
        if (uri == null) {
            document.close();
            Toast.makeText(
                    requireContext(),
                    R.string.pdf_export_error,
                    Toast.LENGTH_SHORT).show();
            return;
        }

        try (OutputStream stream = resolver.openOutputStream(uri)) {
            if (stream == null) throw new IOException("Unable to open PDF stream");
            document.writeTo(stream);
            Toast.makeText(
                    requireContext(),
                    R.string.pdf_exported,
                    Toast.LENGTH_SHORT).show();
        } catch (IOException error) {
            Toast.makeText(
                    requireContext(),
                    R.string.pdf_export_error,
                    Toast.LENGTH_SHORT).show();
        } finally {
            document.close();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (ListenerRegistration listener : listeners) {
            listener.remove();
        }
        listeners.clear();
    }
}
