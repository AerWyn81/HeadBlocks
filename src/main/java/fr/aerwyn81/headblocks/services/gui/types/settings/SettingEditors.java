package fr.aerwyn81.headblocks.services.gui.types.settings;

import com.cryptomorin.xseries.XSound;
import fr.aerwyn81.headblocks.data.TieredReward;
import fr.aerwyn81.headblocks.data.head.visual.RenderMode;
import fr.aerwyn81.headblocks.data.hunt.setting.HuntConfigKeys;
import fr.aerwyn81.headblocks.services.LanguageService;
import fr.aerwyn81.headblocks.utils.bukkit.ParticlesUtils;
import fr.aerwyn81.headblocks.utils.message.MessageUtils;
import org.bukkit.event.inventory.ClickType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class SettingEditors {
    private static final String VALUE = "%value%";
    private static final int SHOWN_LINES = 5;
    private static final String NONE = "none";

    private SettingEditors() {
    }

    public static SettingEditor<Boolean> toggle() {
        return new SettingEditor<>() {
            public String display(Boolean value, LanguageService language) {
                return language.message(Boolean.TRUE.equals(value) ? "Gui.SettingOn" : "Gui.SettingOff");
            }

            public List<String> controls(LanguageService language) {
                return language.messageList("Gui.SettingToggleControls");
            }

            public void onClick(SettingClick<Boolean> click) {
                click.apply().accept(!Boolean.TRUE.equals(click.current()));
            }
        };
    }

    public static SettingEditor<Integer> integer(int small, int large, int min, int max) {
        return new SettingEditor<>() {
            public String display(Integer value, LanguageService language) {
                return String.valueOf(value);
            }

            public List<String> controls(LanguageService language) {
                return steps(language, String.valueOf(small), String.valueOf(large));
            }

            public void onClick(SettingClick<Integer> click) {
                int current = click.current() != null ? click.current() : 0;
                click.apply().accept(Math.max(min, Math.min(max, current + step(click.click(), small, large))));
            }
        };
    }

    public static SettingEditor<Double> decimal(double small, double large, double min, double max) {
        return new SettingEditor<>() {
            public String display(Double value, LanguageService language) {
                return value == null ? "" : decimalText(value);
            }

            public List<String> controls(LanguageService language) {
                return steps(language, decimalText(small), decimalText(large));
            }

            public void onClick(SettingClick<Double> click) {
                double current = click.current() != null ? click.current() : 0;
                double amount = click.click().isShiftClick() ? large : small;
                double next = current + (click.click().isRightClick() ? -amount : amount);
                click.apply().accept(Math.max(min, Math.min(max, Math.round(next * 100) / 100.0)));
            }
        };
    }

    public static SettingEditor<String> text() {
        return parsed(input -> input, value -> value, "Gui.SettingTextPrompt");
    }

    public static <T> SettingEditor<T> parsed(Function<String, T> parse, Function<T, String> show) {
        return parsed(parse, show, "Gui.SettingTextPrompt");
    }

    public static <T> SettingEditor<T> parsed(Function<String, T> parse, Function<T, String> show, String promptKey) {
        return new SettingEditor<>() {
            public String display(T value, LanguageService language) {
                var text = value == null ? "" : show.apply(value);
                return text.isEmpty() ? language.message("Gui.SettingEmpty") : MessageUtils.colorize(text);
            }

            public List<String> controls(LanguageService language) {
                return language.messageList("Gui.SettingTextControls");
            }

            public void onClick(SettingClick<T> click) {
                var language = click.registry().getLanguageService();
                click.prompt(language.message(promptKey),
                        input -> {
                            T parsed = parse.apply(input);
                            if (parsed == null) {
                                click.player().sendMessage(language.message("Gui.SettingInvalid").replace(VALUE, input));
                                click.reopen().run();
                                return;
                            }
                            click.apply().accept(parsed);
                        });
            }
        };
    }

    public static SettingEditor<List<String>> lines() {
        return new SettingEditor<>() {
            public String display(List<String> value, LanguageService language) {
                if (value == null || value.isEmpty()) {
                    return language.message("Gui.SettingEmpty");
                }
                var shown = new ArrayList<String>();
                value.stream().limit(SHOWN_LINES).map(line -> "\n§8• §f" + MessageUtils.colorize(line)).forEach(shown::add);
                if (value.size() > SHOWN_LINES) {
                    shown.add("\n§8• ...");
                }
                return language.message("Gui.SettingLines").replace(VALUE, String.valueOf(value.size())) + String.join("", shown);
            }

            public List<String> controls(LanguageService language) {
                return language.messageList("Gui.SettingLinesControls");
            }

            public void onClick(SettingClick<List<String>> click) {
                var current = click.current() != null ? new ArrayList<>(click.current()) : new ArrayList<String>();
                if (click.click() == ClickType.SHIFT_LEFT) {
                    click.apply().accept(new ArrayList<>());
                    return;
                }
                if (click.click().isRightClick()) {
                    if (!current.isEmpty()) {
                        current.remove(current.size() - 1);
                    }
                    click.apply().accept(current);
                    return;
                }
                var language = click.registry().getLanguageService();
                click.prompt(language.message("Gui.SettingLinePrompt"),
                        input -> {
                            current.add(input);
                            click.apply().accept(current);
                        });
            }
        };
    }

    public static <E extends Enum<E>> SettingEditor<E> choice(E[] values) {
        return new SettingEditor<>() {
            public String display(E value, LanguageService language) {
                return value == null ? language.message("Gui.SettingAuto") : value.name().toLowerCase(Locale.ROOT);
            }

            public List<String> controls(LanguageService language) {
                return language.messageList("Gui.SettingChoiceControls");
            }

            public void onClick(SettingClick<E> click) {
                var list = Arrays.asList(values);
                int index = click.current() == null ? -1 : list.indexOf(click.current());
                click.apply().accept(list.get((index + 1) % list.size()));
            }
        };
    }

    public static SettingEditor<String> sound(boolean optional) {
        return parsed(input -> {
            if (optional && input.equalsIgnoreCase(NONE)) {
                return "";
            }
            try {
                return XSound.parse(input) != null ? input : null;
            } catch (RuntimeException e) {
                return null;
            }
        }, value -> value, optional ? "Gui.SettingSoundPrompt" : "Gui.SettingSoundRequiredPrompt");
    }

    public static SettingEditor<String> particle() {
        return parsed(SettingEditors::particleName, value -> value,
                "Gui.SettingParticlePrompt");
    }

    public static SettingEditor<List<String>> rgbList() {
        return parsed(input -> {
            var colors = new ArrayList<String>();
            for (String rgb : input.trim().split("\\s+")) {
                var parts = rgb.split(",");
                if (parts.length != 3) {
                    return null;
                }
                try {
                    for (String part : parts) {
                        int channel = Integer.parseInt(part.trim());
                        if (channel < 0 || channel > 255) {
                            return null;
                        }
                    }
                } catch (NumberFormatException e) {
                    return null;
                }
                colors.add(rgb);
            }
            return colors;
        }, value -> value == null ? "" : String.join(" ", value), "Gui.SettingColorsPrompt");
    }

    public static SettingEditor<List<TieredReward>> tiers() {
        return new SettingEditor<>() {
            public String display(List<TieredReward> value, LanguageService language) {
                if (value == null || value.isEmpty()) {
                    return language.message("Gui.SettingEmpty");
                }
                return value.stream().map(tier -> String.valueOf(tier.level())).collect(Collectors.joining(", "));
            }

            public List<String> controls(LanguageService language) {
                return language.messageList("Gui.SettingTiersControls");
            }

            public void onClick(SettingClick<List<TieredReward>> click) {
                click.registry().getGuiService().getTieredRewardsGui().open(click.player(), click.current(),
                        tiers -> {
                            var rewarding = tiers.stream().filter(SettingEditors::rewards).toList();
                            click.save().accept(rewarding.isEmpty() ? null : rewarding);
                        },
                        player -> click.reopen().run());
            }
        };
    }

    public static SettingEditor<RenderMode> renderMode() {
        return new SettingEditor<>() {
            public String display(RenderMode value, LanguageService language) {
                return value == null ? "" : value.name().toLowerCase(Locale.ROOT);
            }

            public List<String> controls(LanguageService language) {
                return language.messageList("Gui.SettingRenderModeControls");
            }

            public void onClick(SettingClick<RenderMode> click) {
                var current = click.current() != null ? click.current() : RenderMode.BLOCK;
                if (click.draft()) {
                    click.apply().accept(current.next());
                    return;
                }
                convert(click, current.next(), false);
            }

            @Override
            public void onReset(SettingClick<RenderMode> click, Runnable reset) {
                if (click.draft()) {
                    reset.run();
                    return;
                }
                convert(click, click.registry().getConfigService().renderingMode(), true);
            }
        };
    }

    private static void convert(SettingClick<RenderMode> click, RenderMode target, boolean inherit) {
        var registry = click.registry();
        var language = registry.getLanguageService();
        registry.getGuiService().getConfirmGui().open(click.player(),
                language.message("Gui.SettingRenderModeQuestion").replace(VALUE, target.name().toLowerCase(Locale.ROOT)),
                language.messageList("Gui.SettingRenderModeLore"),
                player -> {
                    var hunt = registry.getHuntService().getHuntById(click.huntId());
                    if (hunt == null) {
                        player.closeInventory();
                        player.sendMessage(language.message("Messages.HuntEditGone").replace("%hunt%", click.huntId()));
                        return;
                    }
                    player.sendMessage(language.message("Messages.HuntRenderingInProgress")
                            .replace("%hunt%", hunt.getId())
                            .replace("%displayName%", hunt.getDisplayName())
                            .replace("%rendering%", target.name().toLowerCase(Locale.ROOT)));
                    registry.getVisualService().convertHunt(hunt, target, report -> {
                        if (inherit) {
                            hunt.getConfig().reset(HuntConfigKeys.RENDERING_MODE);
                            registry.getHuntConfigService().saveHunt(hunt);
                        }
                        registry.getStorageService().incrementHuntVersion();
                        player.sendMessage(language.message("Messages.HuntRenderingDone")
                                .replace("%hunt%", hunt.getId())
                                .replace("%displayName%", hunt.getDisplayName())
                                .replace("%rendering%", target.name().toLowerCase(Locale.ROOT))
                                .replace("%converted%", String.valueOf(report.converted()))
                                .replace("%unchanged%", String.valueOf(report.unchanged()))
                                .replace("%failed%", String.valueOf(report.failed() + report.skipped())));
                    });
                    click.reopen().run();
                },
                player -> click.reopen().run());
    }

    static String particleName(String input) {
        try {
            ParticlesUtils.resolve(input);
            return input.toUpperCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    static boolean rewards(TieredReward tier) {
        return !tier.messages().isEmpty() || !tier.commands().isEmpty() || !tier.broadcastMessages().isEmpty()
                || tier.slotsRequired() != -1;
    }

    public static int step(ClickType click, int small, int large) {
        int amount = click.isShiftClick() ? large : small;
        return click.isRightClick() ? -amount : amount;
    }

    private static List<String> steps(LanguageService language, String small, String large) {
        return language.messageList("Gui.SettingNumberControls").stream()
                .map(line -> line.replace("%small%", small).replace("%large%", large))
                .toList();
    }

    private static String decimalText(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
