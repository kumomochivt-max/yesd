package casino;

import casino.MineCasino.Evento;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

public class MineCasinoClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Tecla K (se puede cambiar en Opciones > Controles)
        KeyMapping tecla = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.minecasino.panel", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (tecla.consumeClick())
                if (ClientPlayNetworking.canSend(MineCasino.Pedido.TYPE))
                    ClientPlayNetworking.send(new MineCasino.Pedido(MineCasino.ABRIR));
        });

        ClientPlayNetworking.registerGlobalReceiver(MineCasino.Orden.TYPE, (orden, context) -> {
            int v = orden.valor();
            context.client().gui.setScreen(
                v == MineCasino.ABRIR ? new Panel() : new Maquina(Evento.values()[v]));
        });
    }

    // Color c con transparencia a (0-255)
    static int alfa(int c, int a) { return (a << 24) | (c & 0xFFFFFF); }

    static void marco(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y0 + 1, c);
        g.fill(x0, y1 - 1, x1, y1, c);
        g.fill(x0, y0 + 1, x0 + 1, y1 - 1, c);
        g.fill(x1 - 1, y0 + 1, x1, y1 - 1, c);
    }

    static void icono(GuiGraphicsExtractor g, Evento ev, int cx, int cy, float escala) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(escala, escala);
        g.item(new ItemStack(ev.icono), -8, -8);
        g.pose().popMatrix();
    }

    static class Panel extends Screen {
        private static final String[] INFO = {
            "Combate entre jugadores", "Encuentra el botín escondido", "Salta y llega primero",
            "Rompe el suelo de tus rivales", "Construye el mejor diseño", "Sobrevivan todos juntos"};
        private static final int W = 108, H = 58, SEP = 8;

        Panel() { super(Component.literal("✦ PANEL DE EVENTOS ✦")); }

        private int cartaX(int i) { return width / 2 - (W * 3 + SEP * 2) / 2 + (i % 3) * (W + SEP); }
        private int cartaY(int i) { return height / 2 - 48 + (i / 3) * (H + SEP); }

        private int bajo(double mx, double my) {
            for (int i = 0; i < Evento.values().length; i++)
                if (mx >= cartaX(i) && mx < cartaX(i) + W && my >= cartaY(i) && my < cartaY(i) + H) return i;
            return -1;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
            super.extractRenderState(g, mx, my, a);
            int x0 = width / 2 - 182, x1 = width / 2 + 182, y0 = height / 2 - 90, y1 = height / 2 + 96;
            g.fillGradient(x0, y0, x1, y1, 0xEE2A1B45, 0xEE0E0A1C);
            marco(g, x0, y0, x1, y1, 0xFFB388FF);
            g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 3, 0xFFFF4FD8);
            g.centeredText(font, title, width / 2, y0 + 12, 0xFFFFE082);
            g.centeredText(font, Component.literal("Elige qué evento saldrá en la máquina"), width / 2, y0 + 26, 0xFFB0A8C8);

            int sobre = bajo(mx, my);
            for (Evento ev : Evento.values()) {
                int i = ev.ordinal();
                boolean h = i == sobre;
                int x = cartaX(i), y = cartaY(i) - (h ? 3 : 0);
                g.fill(x + 3, y + 4, x + W + 3, y + H + 4, 0x66000000);
                g.fillGradient(x, y, x + W, y + H, alfa(ev.color, h ? 170 : 90), 0xF0120C22);
                // franja inclinada
                for (int f = 0; f < H; f++)
                    g.fill(x, y + f, x + 16 - f * 10 / H, y + f + 1, ev.color);
                marco(g, x, y, x + W, y + H, h ? 0xFFFFFFFF : alfa(ev.color, 200));
                icono(g, ev, x + W / 2 + 4, y + 22, h ? 1.8f : 1.5f);
                String n = ev == Evento.CONSTRUCCION ? "Construcción" : ev == Evento.TESORO ? "Tesoro"
                    : ev == Evento.PARKOUR ? "Parkour" : ev.nombre;
                g.centeredText(font, Component.literal(n), x + W / 2 + 4, y + 43, 0xFFFFFFFF);
            }
            String pie = sobre >= 0 ? INFO[sobre % INFO.length] : "Pulsa ESC para volver";
            g.centeredText(font, Component.literal(pie), width / 2, y1 - 13, 0xFFD1C4E9);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent e, boolean doble) {
            int i = bajo(e.x(), e.y());
            if (e.button() == 0 && i >= 0) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK, 1.4f));
                ClientPlayNetworking.send(new MineCasino.Pedido(i));
                onClose();
                return true;
            }
            return super.mouseClicked(e, doble);
        }

        @Override public boolean isPauseScreen() { return false; }
    }

    static class Maquina extends Screen {
        private final Evento elegido;
        private int t = 0;

        Maquina(Evento elegido) {
            super(Component.literal("MÁQUINA DE EVENTOS"));
            this.elegido = elegido;
        }

        private void sonar(SimpleSoundInstance s) { Minecraft.getInstance().getSoundManager().play(s); }

        @Override
        public void tick() {
            t++;
            if (t == 8) sonar(SimpleSoundInstance.forUI(SoundEvents.LEVER_CLICK, 0.7f));
            if (t > 20 && t < 140 && t % 3 == 0) sonar(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT, 1.5f));
            if (t == 80 || t == 110 || t == 140) sonar(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.2f));
            if (t == 150) sonar(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f));
            if (t >= MineCasino.DURACION) onClose();
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
            super.extractRenderState(g, mx, my, a);
            int cx = width / 2, cy = height / 2;
            float ahora = t + a;
            boolean gano = t >= 150;
            int color = elegido.color;
            Evento[] lista = Evento.values();

            // Rayos de luz girando
            for (int i = 0; i < 12; i++) {
                g.pose().pushMatrix();
                g.pose().translate(cx, cy);
                g.pose().rotate(ahora * 0.02f + i * (float) Math.PI / 6);
                int c = gano ? color : (i % 2 == 0 ? 0xFFFF4FD8 : 0xFF40C4FF);
                for (int s = 1; s <= 5; s++)
                    g.fill((s - 1) * 45, -s * 4, s * 45, s * 4, alfa(c, 55 - s * 8));
                g.pose().popMatrix();
            }

            // Cuerpo de la máquina
            int x0 = cx - 112, x1 = cx + 92, y0 = cy - 88, y1 = cy + 80;
            g.fill(x0 + 6, y0 + 6, x1 + 6, y1 + 6, 0x77000000);
            g.fillGradient(x0, y0, x1, y1, 0xFFFFE082, 0xFFB26A00);
            g.fillGradient(x0 + 5, y0 + 5, x1 - 5, y1 - 5, 0xFF6A1B9A, 0xFF1A0B33);
            g.centeredText(font, Component.literal("★ RULETA DE EVENTOS ★"), cx - 10, y0 + 14, 0xFFFFF59D);

            // Bombillas que corren alrededor
            int paso = (int) (ahora / (gano ? 2 : 4));
            int n = 0;
            for (int x = x0 + 4; x < x1 - 6; x += 12, n++) {
                bombilla(g, x, y0 - 1, (n + paso) % 3 == 0, gano ? color : 0xFFFFFFFF);
                bombilla(g, x, y1 - 5, (n - paso + 300) % 3 == 0, gano ? color : 0xFFFFFFFF);
            }

            // Rodillos
            for (int r = 0; r < 3; r++) {
                int x = cx - 94 + r * 58, y = cy - 52;
                float parada = 60 + r * 30;
                float giro = Math.max(0, ahora - 20);
                float falta = Math.max(0, parada - giro) / parada;
                float pos = elegido.ordinal() - falta * falta * (36 + r * 12);
                float desde = giro - parada;
                if (desde > 0 && desde < 8) pos += (float) Math.sin(desde / 8 * Math.PI) * 0.18f; // rebote
                int base = (int) Math.floor(pos);
                float resto = pos - base;

                g.fill(x - 3, y - 3, x + 51, y + 105, 0xFFFFD54F);
                g.fill(x, y, x + 48, y + 102, 0xFFFFFDF5);
                g.enableScissor(x, y, x + 48, y + 102);
                for (int i = -2; i <= 2; i++) {
                    Evento ev = lista[Math.floorMod(base + i, lista.length)];
                    int centro = y + 51 - Math.round((i - resto) * 36);
                    g.fill(x + 6, centro - 15, x + 42, centro + 15, alfa(ev.color, 90));
                    marco(g, x + 6, centro - 15, x + 42, centro + 15, ev.color);
                    icono(g, ev, x + 24, centro, 1.6f);
                }
                g.fillGradient(x, y, x + 48, y + 30, 0xCC000000, 0x00000000);
                g.fillGradient(x, y + 72, x + 48, y + 102, 0x00000000, 0xCC000000);
                g.disableScissor();
                if (desde > 0)
                    marco(g, x + 2, y + 33, x + 46, y + 69, gano && (t / 3) % 2 == 0 ? 0xFFFFFFFF : color);
            }
            if (gano)
                g.centeredText(font, Component.literal("✦ " + elegido.nombre + " ✦"), cx - 10, cy + 61, color);

            // Palanca
            float baja = ahora < 12 ? ahora / 12f : Math.max(0, 1 - (ahora - 12) / 12f);
            int px = cx + 112, py = cy - 42 + Math.round(baja * 62);
            g.fill(x1, cy + 14, px + 5, cy + 28, 0xFF9E9E9E);
            g.fill(px - 3, Math.min(py, cy + 20), px + 3, Math.max(py, cy + 20), 0xFFEEEEEE);
            g.fill(px - 7, py - 10, px + 7, py + 10, 0xFFD50000);
            g.fill(px - 10, py - 7, px + 10, py + 7, 0xFFD50000);
            g.fill(px - 5, py - 6, px - 1, py - 2, 0xFFFF8A80);

            if (gano) {
                // Bordes de la pantalla del color ganador
                int fuerza = (int) (190 + 50 * Math.sin(ahora * 0.3f));
                for (int i = 0; i < 24; i++) {
                    int c = alfa(color, fuerza * (24 - i) / 24);
                    marco(g, i, i, width - i, height - i, c);
                }
                // Confeti que cae desde arriba
                float tiempo = ahora - 150;
                for (int i = 0; i < 160; i++) {
                    float y = -10 - (i * 37 % 90) + tiempo * (3f + i % 5);
                    if (y < -10 || y > height) continue;
                    g.pose().pushMatrix();
                    g.pose().translate(Math.floorMod(i * 97, width) + (float) Math.sin(tiempo * 0.15f + i) * 8, y);
                    g.pose().rotate(tiempo * 0.2f + i);
                    g.fill(-3, -2, 3, 2, i % 3 == 0 ? color : lista[i % lista.length].color);
                    g.pose().popMatrix();
                }
            }
        }

        private void bombilla(GuiGraphicsExtractor g, int x, int y, boolean on, int c) {
            if (on) g.fill(x - 1, y - 1, x + 7, y + 7, alfa(c, 90));
            g.fill(x, y, x + 6, y + 6, on ? c : 0xFF7A5C20);
        }

        @Override public boolean isPauseScreen() { return false; }
    }
}
