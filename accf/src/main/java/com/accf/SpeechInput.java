package com.accf;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;

import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

public class SpeechInput {

    private static final String MODEL_PATH_ENGLISH = "D:\\AccF\\models\\vosk-model-small-en-us-0.15";
    private static final String MODEL_PATH_HINDI   = "D:\\AccF\\models\\vosk-model-small-hi-0.22";

    public static String captureSpeech(String language) throws Exception {
        String modelPath = language.equalsIgnoreCase("hindi")
                ? MODEL_PATH_HINDI
                : MODEL_PATH_ENGLISH; // default to English

        // Reduce logs
        LibVosk.setLogLevel(LogLevel.WARNINGS);

        try (Model model = new Model(modelPath);
             Recognizer recognizer = new Recognizer(model, 16000.0f)) {

            AudioFormat format = new AudioFormat(16000f, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
            try (TargetDataLine line = (TargetDataLine) AudioSystem.getLine(info)) {
                line.open(format);
                line.start();
                
                byte[] buffer = new byte[4096];
                long start = System.currentTimeMillis();
                
                System.out.println("🎤 Speak now...");
                
                while (System.currentTimeMillis() - start < 8000) { // max 8 seconds listening
                    int bytesRead = line.read(buffer, 0, buffer.length);
                    if (bytesRead > 0 && recognizer.acceptWaveForm(buffer, bytesRead)) {
                        line.stop();
                        line.close();
                        
                        // Return raw result (JSON string) for now
                        return recognizer.getResult();
                        
                    }
                }
                
                line.stop();
            }
            return recognizer.getFinalResult();

        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("Choose language (english/hindi) and then speak...");

        String language = "english"; // default
        String resultText = captureSpeech(language);

        System.out.println("📝 Recognition Result: " + resultText);
    }
}
