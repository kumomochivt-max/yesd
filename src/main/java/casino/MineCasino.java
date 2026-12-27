package casino;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import io.netty.buffer.ByteBuf;

public class MineCasino implements ModInitializer {

    // Cambia aquí tus eventos: nombre, objeto y color
    public enum Evento {
        PVP("Torneo PvP", Items.REDSTONE_BLOCK, 0xFFE53935),
        TESORO("Búsqueda del tesoro", Items.GOLD_BLOCK, 0xFFFFC107),
        PARKOUR("Carrera de parkour", Items.EMERALD_BLOCK, 0xFF43A047),
        SPLEEF("Spleef", Items.DIAMOND_BLOCK, 0xFF26C6DA),
        CONSTRUCCION("Concurso de construcción", Items.LAPIS_BLOCK, 0xFF3F51B5),
        JEFE("Invasión del jefe", Items.AMETHYST_BLOCK, 0xFFAB47BC);

        public final String nombre;
        public final Item icono;
        public final int color;
        Evento(String n, Item i, int c) { nombre = n; icono = i; color = c; }
    }

    public static final int ABRIR = -1;
    public static final int DURACION = 210; // ticks

    // Cliente -> servidor: ABRIR o el número del evento elegido
    public record Pedido(int valor) implements CustomPacketPayload {
        public static final Type<Pedido> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("minecasino", "pedido"));
        public static final StreamCodec<ByteBuf, Pedido> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Pedido::valor, Pedido::new);
        @Override public Type<Pedido> type() { return TYPE; }
    }

    // Servidor -> cliente: ABRIR el panel o girar hacia un evento
    public record Orden(int valor) implements CustomPacketPayload {
        public static final Type<Orden> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("minecasino", "orden"));
        public static final StreamCodec<ByteBuf, Orden> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Orden::valor, Orden::new);
        @Override public Type<Orden> type() { return TYPE; }
    }

    private Evento actual;
    private int restante;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(Pedido.TYPE, Pedido.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Orden.TYPE, Orden.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(Pedido.TYPE, (pedido, context) -> {
            ServerPlayer jugador = context.player();
            // Solo admins (OP): se comprueba siempre en el servidor
            if (!jugador.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) return;
            int v = pedido.valor();
            if (v == ABRIR) {
                ServerPlayNetworking.send(jugador, new Orden(ABRIR));
            } else if (actual == null && v >= 0 && v < Evento.values().length) {
                actual = Evento.values()[v];
                restante = DURACION;
                for (ServerPlayer p : PlayerLookup.all(context.server()))
                    if (ServerPlayNetworking.canSend(p, Orden.TYPE))
                        ServerPlayNetworking.send(p, new Orden(v));
            }
        });

        // Anuncia en el chat cuando termina la animación
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (actual == null || --restante > 0) return;
            server.getPlayerList().broadcastSystemMessage(
                Component.literal("[Evento] ¡El próximo evento será: " + actual.nombre + "!")
                    .withStyle(ChatFormatting.GOLD), false);
            actual = null;
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> actual = null);
    }
}
