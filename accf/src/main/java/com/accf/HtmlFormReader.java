package com.accf;

import java.io.InputStream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.Select;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import com.sun.speech.freetts.Voice;
import com.sun.speech.freetts.VoiceManager;

public class HtmlFormReader {

    private static final String MODEL_PATH = "D:/AccF/models/vosk-model-small-en-us-0.15";
    private static final String DRIVER_PATH = "D:/AccF/driver/chromedriver.exe";

    public static void main(String[] args) throws Exception {

        // Load HTML form
        InputStream input = HtmlFormReader.class.getClassLoader()
                .getResourceAsStream("myform.html");
        if (input == null) {
            System.out.println("Could not find form file in resources.");
            return;
        }
        Document doc = Jsoup.parse(input, "UTF-8", "");
        Elements inputFields = doc.select("input[name], textarea[name], select[name]");
        if (inputFields.isEmpty()) {
            System.out.println("No form fields found.");
            return;
        }

        // Launch Chrome
        System.setProperty("webdriver.chrome.driver", DRIVER_PATH);
        WebDriver driver = new ChromeDriver();
        driver.get("file:///D:/AccF/src/main/resources/myform.html");

        VoiceManager vm = VoiceManager.getInstance();
        Voice voice = vm.getVoice("kevin");

        StringBuilder formSummary = new StringBuilder(); // To collect all inputs
        int currentField = 0;

        while (currentField < inputFields.size()) {
            Element field = inputFields.get(currentField);
            String fieldName = field.attr("name");
            String tagName = field.tagName();

            WebElement webElement = driver.findElement(By.name(fieldName));
            highlightField(driver, webElement); // Highlight current field

            if (voice != null) {
                voice.allocate();
                voice.speak("Please say your " + fieldName);
                voice.deallocate();
            }

            String spokenValue = null;
            int retries = 0;

            // Retry mechanism for unrecognized input
            while (retries < 3) {
                spokenValue = listenForInput();
                if (spokenValue == null || spokenValue.trim().isEmpty()) {
                    if (voice != null) {
                        voice.allocate();
                        voice.speak("Sorry, I did not catch that. Please repeat.");
                        voice.deallocate();
                    }
                    retries++;
                } else {
                    break;
                }
            }

            if (spokenValue == null || spokenValue.trim().isEmpty()) {
                System.out.println("⚠ Moving to next field due to repeated unrecognized input.");
                currentField++;
                continue;
            }

            spokenValue = spokenValue.toLowerCase().trim();
            System.out.println("🎙 You said: " + spokenValue);

            // Handle navigation commands
            if (spokenValue.equals("next")) {
                currentField++;
                continue;
            } else if (spokenValue.equals("back")) {
                if (currentField > 0) currentField--;
                continue;
            }

            // Fill field based on tag
            if (tagName.equals("input") || tagName.equals("textarea")) {
                webElement.clear();
                webElement.sendKeys(spokenValue);
            } else if (tagName.equals("select")) {
                Select dropdown = new Select(webElement);
                boolean matched = false;
                for (WebElement option : dropdown.getOptions()) {
                    if (option.getText().equalsIgnoreCase(spokenValue)) {
                        dropdown.selectByVisibleText(option.getText());
                        matched = true;
                        break;
                    }
                }
                if (!matched) {
                    System.out.println("⚠ Could not match spoken input to any option. Skipping select.");
                }
            }

            // Append to form summary
            formSummary.append(fieldName).append(": ").append(spokenValue).append("\n");

            // Remove highlight after filling
            removeHighlight(driver, webElement);

            currentField++;
        }

        // Final confirmation before submission
        if (voice != null) {
            voice.allocate();
            voice.speak("You have filled the form as follows:");
            voice.speak(formSummary.toString());
            voice.speak("Do you want to submit the form? Say yes to submit, or no to cancel.");
            voice.deallocate();
        }

        String confirmation = listenForInput().toLowerCase().trim();
        if (confirmation.contains("yes")) {
            try {
                WebElement submitBtn = driver.findElement(By.cssSelector("input[type='submit'], button[type='submit']"));
                submitBtn.click();
                System.out.println("✅ Form submitted!");
                if (voice != null) {
                    voice.allocate();
                    voice.speak("Form submitted successfully!");
                    voice.deallocate();
                }
            } catch (Exception e) {
                System.err.println("⚠ Submit button not found: " + e.getMessage());
            }
        } else {
            System.out.println("❌ Form submission cancelled by user.");
            if (voice != null) {
                voice.allocate();
                voice.speak("Form submission cancelled.");
                voice.deallocate();
            }
        }

        driver.quit(); // Close browser at end
    }

    // Highlight a field in Chrome
    private static void highlightField(WebDriver driver, WebElement element) {
        String js = "arguments[0].style.border='3px solid red'";
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(js, element);
    }

    // Remove highlight
    private static void removeHighlight(WebDriver driver, WebElement element) {
        String js = "arguments[0].style.border=''";
        ((org.openqa.selenium.JavascriptExecutor) driver).executeScript(js, element);
    }

    // Listen for voice input using Vosk
    private static String listenForInput() {
        LibVosk.setLogLevel(LogLevel.WARNINGS);
        String resultText = "";

        try (Model model = new Model(MODEL_PATH);
             Recognizer recognizer = new Recognizer(model, 16000)) {

            AudioFormat format = new AudioFormat(16000, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);

            if (!AudioSystem.isLineSupported(info)) {
                return "";
            }

            try (TargetDataLine microphone = (TargetDataLine) AudioSystem.getLine(info)) {
                microphone.open(format);
                microphone.start();

                byte[] buffer = new byte[4096];
                System.out.println("🎤 Speak now...");

                while (true) {
                    int bytesRead = microphone.read(buffer, 0, buffer.length);
                    if (bytesRead < 0) break;

                    if (recognizer.acceptWaveForm(buffer, bytesRead)) {
                        resultText = recognizer.getResult(); // JSON string
                        // Extract plain text from JSON
                        int idx = resultText.indexOf("\"text\" : \"");
                        if (idx != -1) {
                            int start = idx + 10;
                            int end = resultText.indexOf("\"", start);
                            if (end != -1) {
                                resultText = resultText.substring(start, end);
                            }
                        }
                        break;
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error during speech recognition: " + e.getMessage());
        }

        return resultText;
    }
}
