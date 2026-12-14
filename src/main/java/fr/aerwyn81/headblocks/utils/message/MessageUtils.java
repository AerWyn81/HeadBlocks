package fr.aerwyn81.headblocks.utils.message;

import com.google.common.base.Strings;
import fr.aerwyn81.headblocks.data.hunt.HuntConfig;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.utils.message.color.IridiumColorAPI;
import org.bukkit.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class MessageUtils {

    private MessageUtils() {
    }

    public static String formatScore(double value) {
        return java.math.BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    /**
     * Format a message with chat format and color (& or hexa)
     * Support MC Version 12.2 -> 1.16+
     *
     * @param message with {#RRGGBB}
     * @return Formatted string to be displayed by SpigotAPI
     */
    public static String colorize(String message) {
        return IridiumColorAPI.process(message);
    }

    public static String unColorize(String name) {
        return IridiumColorAPI.stripColorFormatting(name);
    }

    /**
     * Clean message string
     *
     * @param message to translate
     * @return clean message translated
     */
    public static String centerMessage(String message) {
        return message.contains("{center}") ? sendCenteredString(message.replace("{center}", "")) : message;
    }

    public static String createProgressBar(int current, int max, HuntConfig config) {
        return createProgressBar(current, max, config.get(HuntConfigKeys.PROGRESS_BAR_BARS),
                config.get(HuntConfigKeys.PROGRESS_BAR_SYMBOL), config.get(HuntConfigKeys.PROGRESS_BAR_COMPLETED_COLOR),
                config.get(HuntConfigKeys.PROGRESS_BAR_NOT_COMPLETED_COLOR));
    }

    /**
     * Create a progress bar
     *
     * @param current           current progression
     * @param max               max progression
     * @param totalBars         number of bars
     * @param symbol            symbol to show
     * @param completedColor    color when completed
     * @param notCompletedColor color when not completed
     * @return progress bar string
     */
    public static String createProgressBar(int current, int max, int totalBars, String symbol, String completedColor, String notCompletedColor) {
        if (max <= 0) {
            return colorize(Strings.repeat(notCompletedColor + symbol, totalBars));
        }

        float percent = (float) current / max;
        int progressBars = Math.min((int) (totalBars * percent), totalBars);

        return colorize(Strings.repeat(completedColor + symbol, progressBars) +
                Strings.repeat(notCompletedColor + symbol, totalBars - progressBars));
    }

    /**
     * Return a random list of random colors
     *
     * @return list of color
     */
    public static List<Color> getRandomColors() {
        ArrayList<Color> colors = new ArrayList<>();
        for (int i = 0; i < ThreadLocalRandom.current().nextInt(1, 4); i++) {
            colors.add(Color.fromRGB(ThreadLocalRandom.current().nextInt(256), ThreadLocalRandom.current().nextInt(256), ThreadLocalRandom.current().nextInt(256)));
        }

        return colors;
    }

    /**
     * Allow to center a message in chat
     * Thanks to @SirSpoodles
     *
     * @param message to center
     * @return string centered
     */
    public static String sendCenteredString(String message) {
        String[] lines = message.split("\n", 40);
        StringBuilder returnMessage = new StringBuilder();

        for (String line : lines) {
            int toCompensate = 154 - calculatePxSize(line) / 2;

            if (toCompensate < 0) {
                returnMessage.append(splitOverflowingLine(line));
            } else {
                returnMessage.append(centerPadding(toCompensate)).append(line).append("\n");
            }
        }

        return returnMessage.toString();
    }

    private static String splitOverflowingLine(String line) {
        String[] words = line.split(" ");

        StringBuilder subLine = new StringBuilder();
        StringBuilder subLineBelow = new StringBuilder();
        for (String word : words) {
            StringBuilder target = calculatePxSize(word + subLine) <= 154 ? subLine : subLineBelow;
            if (!target.isEmpty()) {
                target.append(" ");
            }

            target.append(word);
        }

        return sendCenteredString(subLine.toString()) + "\n" + sendCenteredString(subLineBelow.toString());
    }

    private static String centerPadding(int toCompensate) {
        int spaceLength = DefaultFont.SPACE.getLength() + 1;
        int compensated = 0;
        StringBuilder sb = new StringBuilder();

        while (compensated < toCompensate) {
            sb.append(" ");
            compensated += spaceLength;
        }

        return sb.toString();
    }

    private static int calculatePxSize(String message) {
        int messagePxSize = 0;
        boolean previousCode = false;
        boolean isBold = false;
        for (char c : message.toCharArray()) {
            if (c == '§') {
                previousCode = true;
            } else if (previousCode) {
                previousCode = false;
                isBold = (c == 'l');
            } else {
                DefaultFont dFI = DefaultFont.getDefaultFontInfo(c);
                messagePxSize = isBold ? (messagePxSize + dFI.getBoldLength()) : (messagePxSize + dFI.getLength());
                messagePxSize++;
            }
        }

        return messagePxSize;
    }
}
