package com.example.texttospeech;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private final Map<String, Locale> languageMap = new LinkedHashMap<>();
    private TextToSpeech tts;
    private SpeechRecognizer speechRecognizer;
    private Intent recognizerIntent;
    private ActivityResultLauncher<String> recordAudioPermissionLauncher;
    private EditText inputText;
    private Button btnListen;
    private Spinner languageSpinner;
    private boolean isListening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        inputText = findViewById(R.id.inputText);
        Button btnSpeak = findViewById(R.id.btnSpeak);
        btnListen = findViewById(R.id.btnListen);
        languageSpinner = findViewById(R.id.languageSpinner);

        setupLanguages();
        setupLanguageSpinner();
        setupPermissionLauncher();
        setupTextToSpeech();
        setupSpeechRecognizer();

        btnSpeak.setOnClickListener(v -> speakInputText());
        btnListen.setOnClickListener(v -> startListeningForSpeech());
        languageSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                applySelectedLanguageToTts();
                updateRecognizerLanguage();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {

            }
        });
    }

    private void setupLanguages() {
        languageMap.put(getString(R.string.language_english_us), Locale.US);
        languageMap.put(getString(R.string.language_english_uk), Locale.UK);
        languageMap.put(getString(R.string.language_spanish), new Locale("es", "ES"));
        languageMap.put(getString(R.string.language_french), Locale.FRANCE);
        languageMap.put(getString(R.string.language_german), Locale.GERMANY);
    }

    private void setupLanguageSpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, new ArrayList<>(languageMap.keySet()));
        languageSpinner.setAdapter(adapter);
    }

    private void setupPermissionLauncher() {
        recordAudioPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        startListeningInternal();
                    } else {
                        Toast.makeText(this, R.string.record_audio_denied, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void setupTextToSpeech() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                applySelectedLanguageToTts();
            } else {
                Toast.makeText(this, R.string.tts_init_failed, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            btnListen.setEnabled(false);
            btnListen.setText(R.string.speech_to_text_unavailable);
            return;
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { isListening = true; btnListen.setText(R.string.listening); }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { isListening = false; btnListen.setText(R.string.speak_to_text); }
            @Override public void onError(int error) { isListening = false; btnListen.setText(R.string.speak_to_text); Toast.makeText(MainActivity.this, getString(R.string.speech_error, error), Toast.LENGTH_SHORT).show(); }
            @Override public void onResults(Bundle results) {
                isListening = false;
                btnListen.setText(R.string.speak_to_text);
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    inputText.setText(matches.get(0));
                    inputText.setSelection(inputText.getText().length());
                } else {
                    Toast.makeText(MainActivity.this, R.string.no_speech_recognized, Toast.LENGTH_SHORT).show();
                }
            }
            @Override public void onPartialResults(Bundle partialResults) { }
            @Override public void onEvent(int eventType, Bundle params) { }
        });

        recognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        updateRecognizerLanguage();
    }

    private void updateRecognizerLanguage() {
        if (recognizerIntent == null) {
            return;
        }
        Locale locale = getSelectedLocale();
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale.toLanguageTag());
        recognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale.toLanguageTag());
    }

    private void applySelectedLanguageToTts() {
        if (tts == null) {
            return;
        }
        Locale locale = getSelectedLocale();
        int result = tts.setLanguage(locale);
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            Toast.makeText(this, R.string.language_not_supported, Toast.LENGTH_SHORT).show();
        }
    }

    private Locale getSelectedLocale() {
        String selected = (String) languageSpinner.getSelectedItem();
        Locale locale = languageMap.get(selected);
        return locale != null ? locale : Locale.US;
    }

    private void speakInputText() {
        if (tts == null) {
            Toast.makeText(this, R.string.tts_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }

        String text = inputText.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.enter_text_to_speak, Toast.LENGTH_SHORT).show();
            return;
        }

        applySelectedLanguageToTts();
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tts_utterance");
    }

    private void startListeningForSpeech() {
        if (speechRecognizer == null || recognizerIntent == null) {
            Toast.makeText(this, R.string.speech_to_text_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }

        if (isListening) {
            speechRecognizer.stopListening();
            return;
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
            return;
        }

        startListeningInternal();
    }

    private void startListeningInternal() {
        if (speechRecognizer == null) {
            return;
        }
        updateRecognizerLanguage();
        speechRecognizer.startListening(recognizerIntent);
    }

    @Override
    protected void onDestroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
            speechRecognizer = null;
        }
        if (tts != null) {
            tts.stop();
            tts.shutdown();
            tts = null;
        }
        super.onDestroy();
    }
}