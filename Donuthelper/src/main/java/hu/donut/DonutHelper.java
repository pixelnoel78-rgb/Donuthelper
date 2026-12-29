package hu.donut;

import java.util.regex.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.*;

public class DonutHelper implements ClientModInitializer {
    // Ha a szerver mas szoveggel irja ki a fizetest, ezt a mintat kell atirni
    private static final Pattern PAY = Pattern.compile(
            "^(\\.?\\w{2,16}) (?:has )?(?:paid|sent) you \\$?([\\d,]+(?:\\.\\d+)?)([KMB]?)", Pattern.CASE_INSENSITIVE);
    private String payer, amount;
    private boolean big;
    private int ticks;

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            Matcher m = PAY.matcher(msg.getString().replaceAll("§.", "").trim());
            if (!overlay && m.find()) {
                String unit = m.group(3).toUpperCase();
                double v = Double.parseDouble(m.group(2).replace(",", ""))
                        * (unit.equals("K") ? 1e3 : unit.equals("M") ? 1e6 : unit.equals("B") ? 1e9 : 1);
                show(m.group(1), "$" + m.group(2) + unit, v >= 1_000_000);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (ticks <= 0 || mc.player == null) return;
            ticks--;
            if (big && ticks % 15 == 0) firework(mc);
        });
        HudElementRegistry.addLast(Identifier.of("donuthelper", "pay"), (ctx, counter) -> draw(ctx));
        ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
            d.register(literal("paytest")
                    .executes(c -> { show(MinecraftClient.getInstance().getSession().getUsername(), "$500K", false); return 1; })
                    .then(literal("big").executes(c -> { show(MinecraftClient.getInstance().getSession().getUsername(), "$5M", true); return 1; })));
        });
    }

    private void show(String name, String money, boolean isBig) {
        payer = name; amount = money; big = isBig; ticks = isBig ? 140 : 80;
    }

    private void firework(MinecraftClient mc) {
        var r = mc.player.getRandom();
        var look = mc.player.getRotationVec(1);
        double x = mc.player.getX() + look.x * 6 + r.nextGaussian() * 2;
        double y = mc.player.getEyeY() + 2 + r.nextGaussian();
        double z = mc.player.getZ() + look.z * 6 + r.nextGaussian() * 2;
        for (int i = 0; i < 80; i++)
            mc.particleManager.addParticle(ParticleTypes.FIREWORK, x, y, z,
                    r.nextGaussian() * 0.15, r.nextGaussian() * 0.15, r.nextGaussian() * 0.15);
        mc.player.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, 1, 1);
    }

    private void draw(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (ticks <= 0 || mc.getNetworkHandler() == null) return;
        int w = Math.max(140, mc.textRenderer.getWidth(payer) + 44);
        int x = ctx.getScaledWindowWidth() - w - 6, y = 6;
        ctx.fill(x, y, x + w, y + 36, big ? 0xE0806000 : 0xC0000000);
        var entry = mc.getNetworkHandler().getPlayerListEntry(payer);
        if (entry != null) PlayerSkinDrawer.draw(ctx, entry.getSkinTextures(), x + 6, y + 6, 24);
        ctx.drawTextWithShadow(mc.textRenderer, payer, x + 36, y + 8, 0xFFFFFFFF);
        ctx.drawTextWithShadow(mc.textRenderer, amount, x + 36, y + 20, 0xFF55FF55);
    }
}
