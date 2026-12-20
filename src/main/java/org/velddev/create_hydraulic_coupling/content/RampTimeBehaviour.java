package org.velddev.create_hydraulic_coupling.content;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.velddev.create_hydraulic_coupling.Config;

/**
 * Ramp duration setting, stored in ticks (0 = instant).
 * The panel has three rows like Create's brass diode: ticks, seconds and minutes, 0 to 60 each.
 */
public class RampTimeBehaviour extends ScrollValueBehaviour {

    public static final int DEFAULT_TICKS = 40;
    public static final int MAX_TICKS = 60 * 60 * 20; // 60 minutes

    private static final int TICKS_PER_SECOND = 20;
    private static final int TICKS_PER_MINUTE = 60 * TICKS_PER_SECOND;

    public RampTimeBehaviour(Component label, SmartBlockEntity be, ValueBoxTransform slot) {
        super(label, be, slot);
        between(0, MAX_TICKS);  // the default range is 0..1 and setValue clamps to it; the server limit is applied at use
        value = DEFAULT_TICKS;  // direct assignment: we are still inside the block entity's constructor
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        return new ValueSettingsBoard(label, 60, 10,
                CreateLang.translatedOptions("generic.unit", "ticks", "seconds", "minutes"),
                new ValueSettingsFormatter(this::formatSettings));
    }

    /** Panel -> ticks. */
    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrlHeld) {
        int ticks = switch (settings.row()) {
            case 0 -> Math.max(0, settings.value());                     // 0 ticks = instant
            case 1 -> Math.max(1, settings.value()) * TICKS_PER_SECOND;
            default -> Math.max(1, settings.value()) * TICKS_PER_MINUTE;
        };
        ticks = Math.min(ticks, Config.COUPLER_MAX_TIME.get()); // runs on the server: show players what they will get
        if (!settings.equals(getValueSettings()))
            playFeedbackSound(this);
        setValue(ticks);
    }

    /** Ticks -> panel: which row and value to highlight when the panel opens. */
    @Override
    public ValueSettings getValueSettings() {
        if (value > TICKS_PER_MINUTE)
            return new ValueSettings(2, value / TICKS_PER_MINUTE);
        if (value > 60)
            return new ValueSettings(1, value / TICKS_PER_SECOND);
        return new ValueSettings(0, value);
    }

    /** Text shown in the panel for a (row, value) pair. */
    public MutableComponent formatSettings(ValueSettings settings) {
        int v = settings.value();
        return Component.literal(switch (settings.row()) {
            case 0 -> Math.max(0, v) + "t";
            case 1 -> "0:" + (v < 10 ? "0" : "") + Math.max(1, v);
            default -> Math.max(1, v) + ":00";
        });
    }

    /** Text shown in the small box on the block face; usable with withFormatter(RampTimeBehaviour::format). */
    public static String format(int ticks) {
        if (ticks <= 60)
            return ticks + "t";
        if (ticks < TICKS_PER_MINUTE)
            return (ticks / TICKS_PER_SECOND) + "s";
        int seconds = ticks / TICKS_PER_SECOND;
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60);
    }

    @Override
    public String getClipboardKey() {
        return "RampTime";
    }

    /**
     * Identifies this behaviour in Create's value-settings packet. Every behaviour returns 0 by default,
     * and the server applies the panel's choice to the first behaviour with a matching id:
     * without this, the duration panel would set the curve (added first) instead.
     */
    @Override
    public int netId() {
        return 1;
    }
}
