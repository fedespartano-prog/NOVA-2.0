package com.novatwo.assistant.voice;

import android.Manifest;
import android.content.Context;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.core.app.ActivityScenario;

import com.novatwo.assistant.MainActivity;
import com.novatwo.assistant.PaolaVoiceBridge;

import com.google.android.gms.auth.api.identity.Identity;
import com.novatwo.assistant.integrations.GoogleServicesActivity;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.GrantPermissionRule;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class VoiceRuntimeSmokeTest {

    @Rule
    public GrantPermissionRule microphonePermission =
            GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO);

    @Test
    public void mainActivityStartsOnTheEmulator() {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            scenario.onActivity(activity -> assertNotNull(activity.getWindow()));
        }
    }

    @Test
    public void microphoneCaptureAndSpeechRecognizerRuntimeAreReachable() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertEquals(PackageManager.PERMISSION_GRANTED,
                context.checkSelfPermission(Manifest.permission.RECORD_AUDIO));

        int minBuffer = AudioRecord.getMinBufferSize(16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        assertTrue("Android emulator must provide an audio input buffer", minBuffer > 0);

        AudioRecord recorder = new AudioRecord(MediaRecorder.AudioSource.MIC, 16000,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                Math.max(minBuffer, 3200));
        try {
            assertEquals(AudioRecord.STATE_INITIALIZED, recorder.getState());
            recorder.startRecording();
            assertEquals(AudioRecord.RECORDSTATE_RECORDING, recorder.getRecordingState());
            short[] samples = new short[1600];
            int read = recorder.read(samples, 0, samples.length);
            assertTrue("AudioRecord should deliver a buffer from the emulator microphone", read > 0);
        } finally {
            if (recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) recorder.stop();
            recorder.release();
        }

        boolean recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context);
        Log.i("NOVA_VOICE_TEST", "SpeechRecognizer available on emulator: " + recognizerAvailable);
        assertTrue("Google Play emulator must expose an Android speech recognition service",
                recognizerAvailable);
    }

    @Test
    public void offlinePaolaVoiceCanInstallAndSynthesize() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        PaolaVoiceBridge voice = new PaolaVoiceBridge(context);
        AtomicBoolean installed = new AtomicBoolean(voice.isInstalled());
        AtomicReference<String> installError = new AtomicReference<>();
        try {
            if (!installed.get()) {
                CountDownLatch installFinished = new CountDownLatch(1);
                voice.install(new PaolaVoiceBridge.InstallListener() {
                    @Override public void onProgress(int percent) { }
                    @Override public void onComplete(boolean success, String message) {
                        installed.set(success);
                        if (!success) installError.set(message);
                        installFinished.countDown();
                    }
                });
                assertTrue("Paola model download/install timed out: " + installError.get(),
                        installFinished.await(240, TimeUnit.SECONDS));
            }
            assertTrue("Paola offline model did not install: " + installError.get(), installed.get());

            CountDownLatch speechFinished = new CountDownLatch(1);
            AtomicReference<String> speechError = new AtomicReference<>();
            voice.speak("Ciao, sono NOVA. Questa è la prova della voce italiana Paola.",
                    new PaolaVoiceBridge.SpeechListener() {
                        @Override public void onStarted() { }
                        @Override public void onFinished() { speechFinished.countDown(); }
                        @Override public void onError(String message) {
                            speechError.set(message);
                            speechFinished.countDown();
                        }
                    });
            assertTrue("Paola synthesis timed out", speechFinished.await(90, TimeUnit.SECONDS));
            assertNull("Paola synthesis failed: " + speechError.get(), speechError.get());
        } finally {
            voice.release();
        }
    }

    @Test
    public void googleWorkspaceConnectorIsRegisteredAndIdentityClientIsAvailable() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assertNotNull(context.getPackageManager().getActivityInfo(
                new ComponentName(context, GoogleServicesActivity.class), 0));
        try (ActivityScenario<GoogleServicesActivity> scenario =
                     ActivityScenario.launch(GoogleServicesActivity.class)) {
            scenario.onActivity(activity -> assertNotNull(activity.getWindow()));
        }
        assertNotNull("Google Identity client should be available on the Google Play emulator",
                Identity.getAuthorizationClient(context));
    }

    @Test
    public void italianTextToSpeechCanSpeakAResponse() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        CountDownLatch initialized = new CountDownLatch(1);
        AtomicInteger initStatus = new AtomicInteger(TextToSpeech.ERROR);
        TextToSpeech tts = new TextToSpeech(context, status -> {
            initStatus.set(status);
            initialized.countDown();
        });

        try {
            assertTrue("TTS engine initialization timed out", initialized.await(30, TimeUnit.SECONDS));
            assertEquals(TextToSpeech.SUCCESS, initStatus.get());

            int language = tts.setLanguage(Locale.forLanguageTag("it-IT"));
            assertTrue("Italian voice data is not installed on the emulator",
                    language != TextToSpeech.LANG_MISSING_DATA
                            && language != TextToSpeech.LANG_NOT_SUPPORTED);

            CountDownLatch spoken = new CountDownLatch(1);
            AtomicInteger speechStatus = new AtomicInteger(TextToSpeech.ERROR);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String utteranceId) { }
                @Override public void onDone(String utteranceId) {
                    speechStatus.set(TextToSpeech.SUCCESS);
                    spoken.countDown();
                }
                @Override public void onError(String utteranceId) {
                    speechStatus.set(TextToSpeech.ERROR);
                    spoken.countDown();
                }
            });
            int speakResult = tts.speak("Ciao, sono NOVA. Questa è una prova della voce italiana.",
                    TextToSpeech.QUEUE_FLUSH, null, "nova-emulator-voice-test");
            assertEquals("TTS rejected the Italian test phrase", TextToSpeech.SUCCESS, speakResult);
            assertTrue("TTS did not finish the Italian test phrase",
                    spoken.await(25, TimeUnit.SECONDS));
            assertEquals("TTS reported an error while speaking", TextToSpeech.SUCCESS, speechStatus.get());
        } finally {
            tts.shutdown();
        }
    }
}
