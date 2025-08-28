package com.accf;

import com.sun.speech.freetts.Voice;
import com.sun.speech.freetts.VoiceManager;

public class SpeakTest {
    public static void main(String[] args) {
        VoiceManager voiceManager = VoiceManager.getInstance();
        Voice voice = voiceManager.getVoice("kevin");

        if (voice != null) {
            voice.allocate();
            voice.speak("Welcome to the Accessible Form Filler project!");
            voice.deallocate();
        } else {
            System.out.println("Voice not found!");
        }
    }
}
