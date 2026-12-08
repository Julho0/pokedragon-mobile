package net.kdt.pojavlaunch.pokedragon;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Server List Ping do Minecraft, o mesmo que o launcher de PC faz. */
public final class ServerPing {
    /** Jogadores online, ou -1 se o servidor não respondeu. Roda fora da UI thread. */
    public static int onlinePlayers(String host, int port) {
        try (Socket s = new Socket()) {
            s.setSoTimeout(4500);
            s.connect(new InetSocketAddress(host, port), 4500);
            byte[] hostBytes = host.getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream handshake = new ByteArrayOutputStream();
            writeVarInt(handshake, 0x00);
            writeVarInt(handshake, 767); // protocolo do 1.21.1
            writeVarInt(handshake, hostBytes.length);
            handshake.write(hostBytes);
            handshake.write(port >> 8 & 0xFF);
            handshake.write(port & 0xFF);
            writeVarInt(handshake, 1);
            ByteArrayOutputStream packet = new ByteArrayOutputStream();
            writeVarInt(packet, handshake.size());
            handshake.writeTo(packet);
            packet.write(1);
            packet.write(0); // status request
            s.getOutputStream().write(packet.toByteArray());

            DataInputStream in = new DataInputStream(s.getInputStream());
            readVarInt(in); // tamanho do pacote
            readVarInt(in); // id do pacote
            byte[] json = new byte[readVarInt(in)];
            in.readFully(json);
            JSONObject players = new JSONObject(new String(json, StandardCharsets.UTF_8)).optJSONObject("players");
            return players == null ? 0 : players.optInt("online");
        } catch (Exception e) {
            return -1;
        }
    }

    static void writeVarInt(ByteArrayOutputStream out, int value) {
        while ((value & ~0x7F) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    static int readVarInt(InputStream in) throws IOException {
        int result = 0;
        for (int i = 0; i < 5; i++) {
            int b = in.read();
            if (b < 0) throw new EOFException();
            result |= (b & 0x7F) << (7 * i);
            if ((b & 0x80) == 0) return result;
        }
        throw new IOException("VarInt grande demais");
    }

    private ServerPing() {}
}
