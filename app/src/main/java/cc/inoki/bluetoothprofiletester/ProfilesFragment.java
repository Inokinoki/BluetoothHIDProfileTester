package cc.inoki.bluetoothprofiletester;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

public class ProfilesFragment extends Fragment implements AudioProfileMonitor.Listener {
    private AudioProfileMonitor monitor;
    private TextView reportView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profiles, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        reportView = view.findViewById(R.id.profiles_report);
        monitor = new AudioProfileMonitor(requireContext(), this);
        view.findViewById(R.id.profiles_refresh_button).setOnClickListener(v -> monitor.refresh());
        view.findViewById(R.id.voice_start_button).setOnClickListener(v -> {
            boolean ok = monitor.startVoiceRecognition();
            Toast.makeText(requireContext(),
                    ok ? R.string.voice_started : R.string.voice_failed,
                    Toast.LENGTH_SHORT).show();
        });
        view.findViewById(R.id.voice_stop_button).setOnClickListener(v -> {
            boolean ok = monitor.stopVoiceRecognition();
            Toast.makeText(requireContext(),
                    ok ? R.string.voice_stopped : R.string.voice_failed,
                    Toast.LENGTH_SHORT).show();
        });
        monitor.start();
    }

    void onBluetoothReady() {
        if (monitor != null) {
            monitor.start();
            monitor.refresh();
        }
    }

    @Override
    public void onReport(String report) {
        if (reportView != null) {
            reportView.setText(report);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (monitor != null) {
            monitor.refresh();
        }
    }

    @Override
    public void onDestroyView() {
        if (monitor != null) {
            monitor.stop();
        }
        super.onDestroyView();
    }
}
