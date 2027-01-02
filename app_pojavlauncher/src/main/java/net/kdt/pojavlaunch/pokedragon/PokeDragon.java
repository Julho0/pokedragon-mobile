package net.kdt.pojavlaunch.pokedragon;

import com.kdt.mcgui.ProgressLayout;

import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.modloaders.FabricVersion;
import net.kdt.pojavlaunch.modloaders.FabriclikeUtils;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.utils.DownloadUtils;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Modpack do servidor PokeDragon: mesmo manifest.json e mesmas regras do launcher de PC
 * (perfis Normal/Mobile, SHA-256, configs "once", limpeza de mods que saíram do manifesto).
 */
public final class PokeDragon {
    public static final String MANIFEST_URL = "https://raw.githubusercontent.com/Julho0/pokedragon-modpack/main/manifest.json";
    /** O Amethyst renomeia perfis cuja chave não é UUID; um UUID fixo mantém sempre o mesmo perfil. */
    public static final String PROFILE_KEY = UUID.nameUUIDFromBytes("pokedragon".getBytes()).toString();
    /** Padrão é o modpack Mobile ("lite" no manifesto); na engrenagem dá pra trocar pelo Normal. */
    public static final String PREF_MODPACK_NORMAL = "pokedragon_modpack_normal";
    public static final String DISCORD_URL = "https://discord.gg/PrynbHZVu3";
    public static final String WEBSITE_URL = "https://loja.pokedragon.workers.dev/";
    private static final String INSTANCE = "custom_instances/pokedragon";
    /** host:porta gravado no prepare; o jogo abre direto no servidor (--quickPlayMultiplayer). */
    private static final String QUICK_PLAY_FILE = ".pokedragon-server";

    /** Tela inicial → "Modo leve": resolução, memória e gráficos no mínimo; desligar devolve o que estava antes. */
    public static final String PREF_LEVE = "pokedragon_modo_leve";
    /** Abaixo de 480 linhas o Minecraft encolhe os menus e o texto fica difícil de ler no celular. */
    private static final int LEVE_LINHAS = 480;
    private static final String LEVE_OPTIONS = "renderDistance:2\nsimulationDistance:5\ngraphicsMode:0\nao:false\n"
            + "biomeBlendRadius:0\nentityShadows:false\nentityDistanceScaling:0.5\nparticles:2\nmipmapLevels:0\n"
            + "maxFps:60\nenableVsync:false\nrenderClouds:\"false\"\nmenuBackgroundBlurriness:0\n";
    /** Gráficos de antes do modo leve. Existir = o modo leve já foi aplicado no options.txt. */
    private static final String LEVE_BACKUP = ".pokedragon-antes-do-leve";

    private PokeDragon() {}

    public static boolean leve() {
        return LauncherPreferences.DEFAULT_PREF.getBoolean(PREF_LEVE, false);
    }

    /** Celular sem 2 GB livres para o jogo liga o modo leve sozinho, só na primeira abertura; depois vale o que o jogador escolher. */
    public static void leveDeFabrica(android.content.Context ctx) {
        if (LauncherPreferences.DEFAULT_PREF.contains(PREF_LEVE)) return;
        // Grava também o "desligado": sem isso a memória era medida em toda abertura e o modo ligava sozinho depois
        LauncherPreferences.DEFAULT_PREF.edit().putBoolean(PREF_LEVE, false).apply();
        setLeve(ctx, Tools.getFreeDeviceMemory(ctx) < 2048);
    }

    /** Resolução, memória e modpack mudam na hora; os gráficos do jogo, no próximo Jogar (applyLeve). */
    public static void setLeve(android.content.Context ctx, boolean on) {
        android.content.SharedPreferences pref = LauncherPreferences.DEFAULT_PREF;
        if (on == leve()) return;
        android.content.SharedPreferences.Editor edit = pref.edit().putBoolean(PREF_LEVE, on);
        if (on) {
            edit.putInt("leve_antes_resolucao", pref.getInt("resolutionRatio", -1))
                    .putInt("leve_antes_memoria", pref.getInt("allocation", -1))
                    .putBoolean("leve_antes_normal", pref.getBoolean(PREF_MODPACK_NORMAL, false))
                    .putBoolean(PREF_MODPACK_NORMAL, false)
                    .putInt("resolutionRatio", Math.min(Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100),
                            LauncherPreferences.resolutionFor(ctx, LEVE_LINHAS)))
                    .apply();
            // Memória demais é o que faz o Android fechar o jogo: volta para a recomendada do celular
            if (pref.getInt("allocation", 0) > LauncherPreferences.findBestRAMAllocation(ctx)) {
                pref.edit().remove("allocation").apply();
            }
        } else {
            restoreInt(edit, "resolutionRatio", pref.getInt("leve_antes_resolucao", -1));
            restoreInt(edit, "allocation", pref.getInt("leve_antes_memoria", -1));
            edit.putBoolean(PREF_MODPACK_NORMAL, pref.getBoolean("leve_antes_normal", false)).apply();
        }
        LauncherPreferences.loadPreferences(ctx);
    }

    private static void restoreInt(android.content.SharedPreferences.Editor edit, String key, int value) {
        if (value < 0) edit.remove(key); else edit.putInt(key, value);
    }

    /** Aplica uma vez só (o que o jogador mudar depois no jogo fica) e desfaz quando o modo é desligado. */
    static void applyLeve(File dir, boolean on) throws IOException {
        File options = new File(dir, "options.txt");
        File backup = new File(dir, LEVE_BACKUP);
        if (on == backup.isFile() || !options.isFile()) return;
        String current = Tools.read(options);
        if (on) {
            StringBuilder before = new StringBuilder();
            for (String line : current.split("\\r?\\n")) {
                int colon = line.indexOf(':');
                if (colon > 0 && ("\n" + LEVE_OPTIONS).contains("\n" + line.substring(0, colon + 1))) before.append(line).append('\n');
            }
            Tools.write(backup.getAbsolutePath(), before.toString());
            Tools.write(options.getAbsolutePath(), mergeOptions(current, LEVE_OPTIONS));
        } else {
            Tools.write(options.getAbsolutePath(), mergeOptions(current, Tools.read(backup)));
            //noinspection ResultOfMethodCallIgnored
            backup.delete();
        }
    }

    /**
     * O controle de fábrica não tinha a tecla M (inicial e ficha do time) e o botão B mandava F4, não a mochila.
     * Troca só os botões que ainda estão como vieram: quem montou o próprio controle fica como está.
     */
    public static void corrigirBotoes(File controle) throws IOException {
        try {
            JSONObject json = new JSONObject(Tools.read(controle));
            org.json.JSONArray botoes = json.getJSONArray("mControlDataList");
            boolean mudou = false;
            for (int i = 0; i < botoes.length(); i++) {
                JSONObject botao = botoes.getJSONObject(i);
                String nome = botao.optString("name");
                org.json.JSONArray teclas = botao.getJSONArray("keycodes");
                if (nome.equals("Botão") && teclas.getInt(0) == 96) {
                    botao.put("name", "M");
                    teclas.put(0, 77);
                    mudou = true;
                } else if (nome.equals("B") && teclas.getInt(0) == 293) {
                    teclas.put(0, 66);
                    mudou = true;
                }
            }
            if (mudou) Tools.write(controle.getAbsolutePath(), json.toString());
        } catch (JSONException e) {
            android.util.Log.w("PokeDragon", "Controle não lido, fica como está", e);
        }
    }

    public static JSONObject fetchManifest() throws IOException {
        try {
            return new JSONObject(DownloadUtils.downloadString(MANIFEST_URL));
        } catch (JSONException e) {
            throw new IOException("Manifesto do modpack inválido", e);
        }
    }

    /**
     * Máximo de memória que o jogador pode dar ao jogo: tudo, menos 512 MB para o Android não travar.
     * Celular 32 bits ou com menos de 2 GB continua limitado a 1 GB (o Java 32 bits não endereça mais).
     */
    public static int maxRamMb(android.content.Context ctx) {
        int deviceRam = net.kdt.pojavlaunch.Tools.getTotalDeviceMemory(ctx);
        if (net.kdt.pojavlaunch.Architecture.is32BitsDevice() || deviceRam < 2048) return Math.min(1024, deviceRam);
        return deviceRam - 512;
    }

    /**
     * Mínimo que o jogador pode escolher: com pouca folga o Java fica limpando memória e o jogo trava.
     * O modpack Normal fica livre, a recomendação dele é folgada.
     */
    public static int minRamMb(android.content.Context ctx) {
        return LauncherPreferences.DEFAULT_PREF.getBoolean(PREF_MODPACK_NORMAL, false) ? 128 : Math.min(2048, LauncherPreferences.findBestRAMAllocation(ctx));
    }

    /** Adiciona a entrada direta no servidor quando o jogo é a instância PokeDragon. */
    /** Engrenagem → "Entrar direto no servidor". Desligado de fábrica: o jogo abre no menu do Minecraft. */
    public static final String PREF_AUTO_JOIN = "pokedragon_auto_join";

    public static String[] addQuickPlay(String[] args, File gameDir) {
        if (!net.kdt.pojavlaunch.prefs.LauncherPreferences.DEFAULT_PREF.getBoolean(PREF_AUTO_JOIN, false)) return args;
        File server = new File(gameDir, QUICK_PLAY_FILE);
        if (!server.isFile()) return args;
        try {
            String hostPort = Tools.read(server).trim();
            if (hostPort.isEmpty()) return args;
            String[] out = java.util.Arrays.copyOf(args, args.length + 2);
            out[args.length] = "--quickPlayMultiplayer";
            out[args.length + 1] = hostPort;
            return out;
        } catch (IOException e) {
            return args;
        }
    }

    /**
     * Baixa o que mudou, instala o Fabric e deixa o perfil PokeDragon selecionado.
     * Roda fora da UI thread. Sem internet, joga com o que já foi baixado.
     */
    public static void prepare() throws IOException {
        String modpack = modpack();
        File dir = new File(Tools.DIR_GAME_HOME, INSTANCE);
        JSONObject manifest;
        try {
            manifest = fetchManifest();
        } catch (IOException e) {
            LauncherProfiles.load();
            if (LauncherProfiles.mainProfileJson.profiles.containsKey(PROFILE_KEY)) {
                applyLeve(dir, leve());
                select();
                return;
            }
            throw new IOException("Não deu para baixar o modpack. Confira a internet.", e);
        }
        try {
            sync(dir, filesFor(manifest, modpack), modpack);
            applyLeve(dir, leve());
            String host = manifest.optString("serverHost");
            Tools.write(new File(dir, QUICK_PLAY_FILE).getAbsolutePath(),
                    host.isEmpty() ? "" : host + ":" + manifest.optInt("serverPort", 25565));
            String versionId = installFabric(manifest.getString("minecraftVersion"), manifest.getString("loaderVersion"));

            LauncherProfiles.load();
            MinecraftProfile profile = LauncherProfiles.mainProfileJson.profiles.get(PROFILE_KEY);
            if (profile == null) profile = new MinecraftProfile(); // mantém renderer e controles que o jogador mudou
            profile.name = "PokeDragon";
            profile.gameDir = "./" + INSTANCE;
            profile.lastVersionId = versionId;
            // 1.21.1 precisa de OpenGL 3.2: LTW. Celular sem GLES3 cai no primeiro compatível (MainActivity.runCraft)
            if (profile.pojavRendererName == null) profile.pojavRendererName = "opengles3_ltw";
            LauncherProfiles.mainProfileJson.profiles.put(PROFILE_KEY, profile);
            LauncherProfiles.write();
            select();
        } catch (JSONException e) {
            throw new IOException("Manifesto do modpack inválido", e);
        } finally {
            ProgressLayout.clearProgress(ProgressLayout.INSTALL_MODPACK);
        }
    }

    /** "normal" ou "lite", como os perfis do manifest.json. */
    public static String modpack() {
        return LauncherPreferences.DEFAULT_PREF.getBoolean(PREF_MODPACK_NORMAL, false) ? "normal" : "lite";
    }

    private static void select() {
        LauncherPreferences.DEFAULT_PREF.edit().putString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, PROFILE_KEY).apply();
    }

    static List<JSONObject> filesFor(JSONObject manifest, String modpack) throws JSONException {
        JSONArray all = manifest.getJSONArray("files");
        List<JSONObject> files = new ArrayList<>();
        for (int i = 0; i < all.length(); i++) {
            JSONObject f = all.getJSONObject(i);
            JSONArray profiles = f.optJSONArray("profiles");
            boolean included = profiles == null;
            for (int j = 0; profiles != null && j < profiles.length(); j++) {
                if (modpack.equals(profiles.getString(j))) included = true;
            }
            if (included) files.add(f);
        }
        return files;
    }

    private static String installFabric(String gameVersion, String loaderVersion) throws IOException, JSONException {
        if ("latest".equals(loaderVersion)) {
            FabricVersion[] versions = FabriclikeUtils.FABRIC_UTILS.downloadLoaderVersions(gameVersion);
            if (versions == null || versions.length == 0) throw new IOException("Fabric indisponível para " + gameVersion);
            loaderVersion = ((FabricVersion.LoaderDescriptor) versions[0]).loader.version;
        }
        String versionId = "fabric-loader-" + loaderVersion + "-" + gameVersion;
        File json = new File(Tools.DIR_HOME_VERSION, versionId + "/" + versionId + ".json");
        if (json.isFile()) return versionId;
        ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, 100, "Instalando o Fabric");
        String fabricJson = DownloadUtils.downloadString(FabriclikeUtils.FABRIC_UTILS.createJsonDownloadUrl(gameVersion, loaderVersion));
        versionId = new JSONObject(fabricJson).getString("id");
        json = new File(Tools.DIR_HOME_VERSION, versionId + "/" + versionId + ".json");
        //noinspection ResultOfMethodCallIgnored
        json.getParentFile().mkdirs();
        Tools.write(json.getAbsolutePath(), fabricJson);
        return versionId;
    }

    static void sync(File dir, List<JSONObject> files, String modpack) throws IOException, JSONException {
        File modsDir = new File(dir, "mods");
        //noinspection ResultOfMethodCallIgnored
        modsDir.mkdirs();

        // Mods que saíram do manifesto são apagados, como no launcher de PC
        Set<String> listedMods = new HashSet<>();
        for (JSONObject f : files) listedMods.add(f.getString("path").replace('\\', '/').toLowerCase(Locale.ROOT));
        File[] existing = modsDir.listFiles();
        for (int i = 0; existing != null && i < existing.length; i++) {
            String name = existing[i].getName();
            if (name.toLowerCase(Locale.ROOT).endsWith(".jar") && !listedMods.contains(("mods/" + name).toLowerCase(Locale.ROOT))) {
                //noinspection ResultOfMethodCallIgnored
                existing[i].delete();
            }
        }

        File profileMarker = new File(dir, ".pokedragon-profile");
        boolean profileChanged = !profileMarker.isFile() || !modpack.equals(Tools.read(profileMarker).trim());

        long total = 1;
        for (JSONObject f : files) total += f.optLong("size");
        final long totalBytes = total;
        AtomicLong done = new AtomicLong();
        ExecutorService pool = Executors.newFixedThreadPool(4); // 4 por vez, igual ao PC
        try {
            List<Future<Void>> tasks = new ArrayList<>();
            for (JSONObject f : files) {
                tasks.add(pool.submit(() -> {
                    syncOne(dir, f, profileChanged, (bytes, text) -> {
                        int pct = (int) (done.addAndGet(bytes) * 100 / totalBytes);
                        ProgressLayout.setProgress(ProgressLayout.INSTALL_MODPACK, pct, text);
                    });
                    return null;
                }));
            }
            for (Future<Void> task : tasks) task.get();
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof IOException) throw (IOException) cause;
            throw new IOException(cause);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        } finally {
            pool.shutdownNow();
        }
        // Trocar de modpack troca os gráficos do options.txt: o que o modo leve guardou não vale mais
        //noinspection ResultOfMethodCallIgnored
        if (profileChanged) new File(dir, LEVE_BACKUP).delete();
        Tools.write(profileMarker.getAbsolutePath(), modpack);
    }

    interface Progress { void advance(long bytes, String text); }

    private static void syncOne(File dir, JSONObject f, boolean profileChanged, Progress progress) throws IOException, JSONException {
        String path = f.getString("path");
        long size = f.optLong("size");
        File target = safeTarget(dir, path);
        if (isValid(target, f, profileChanged)) {
            progress.advance(size, "Conferindo " + target.getName());
            return;
        }
        // options.txt guarda teclas e volume do jogador: só trocamos as chaves que o modpack define
        String previous = f.optBoolean("once") && "options.txt".equals(path) && target.isFile() ? Tools.read(target) : null;

        //noinspection ResultOfMethodCallIgnored
        target.getParentFile().mkdirs();
        File tmp = new File(target.getPath() + ".tmp");
        for (int attempt = 1; ; attempt++) {
            long got = 0;
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(f.getString("url")).openConnection();
                conn.setConnectTimeout(10_000);
                conn.setReadTimeout(30_000);
                conn.setRequestProperty("User-Agent", "PokeDragon-Mobile");
                if (conn.getResponseCode() / 100 != 2) throw new IOException("HTTP " + conn.getResponseCode() + " ao baixar " + target.getName());
                try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) >= 0) {
                        out.write(buf, 0, n);
                        got += n;
                        progress.advance(n, "Baixando " + target.getName());
                    }
                }
                if (!matches(tmp, f)) throw new IOException("Arquivo corrompido: " + target.getName());
                break;
            } catch (IOException e) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                progress.advance(-got, "Tentando de novo: " + target.getName());
                if (attempt >= 3) throw e;
            }
        }
        if (previous != null) {
            Tools.write(tmp.getAbsolutePath(), mergeOptions(previous, Tools.read(tmp)));
        }
        if (!tmp.renameTo(target)) throw new IOException("Não deu para salvar " + target.getName());
    }

    private static boolean isValid(File target, JSONObject f, boolean profileChanged) throws IOException {
        if (!target.isFile()) return false;
        // Configurações do jogador só são reaplicadas quando ele troca de modpack
        if (f.optBoolean("once")) return !profileChanged;
        return matches(target, f);
    }

    private static boolean matches(File file, JSONObject f) throws IOException {
        long size = f.optLong("size");
        if (size > 0 && file.length() != size) return false;
        // shortcut: só confere sha256 (o que o gerador grava); se o manifesto passar a usar sha512/sha1, conferir esses também
        String sha256 = f.optString("sha256");
        return sha256.isEmpty() || sha256.equalsIgnoreCase(sha256(file));
    }

    static File safeTarget(File base, String rel) throws IOException {
        File target = new File(base, rel.replace('\\', '/').replaceAll("^/+", ""));
        if (!target.getCanonicalPath().startsWith(base.getCanonicalPath() + File.separator)) {
            throw new IOException("Caminho inválido no manifesto: " + rel);
        }
        return target;
    }

    static String sha256(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) >= 0) md.update(buf, 0, n);
            StringBuilder hex = new StringBuilder();
            for (byte b : md.digest()) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    /** Aplica as chaves de overrides (formato options.txt, chave:valor) por cima de current. */
    static String mergeOptions(String current, String overrides) {
        Map<String, String> merged = new LinkedHashMap<>();
        for (String text : new String[]{current, overrides}) {
            for (String line : text.split("\\r?\\n")) {
                int colon = line.indexOf(':');
                if (colon > 0) merged.put(line.substring(0, colon), line.substring(colon + 1));
            }
        }
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> e : merged.entrySet()) out.append(e.getKey()).append(':').append(e.getValue()).append('\n');
        return out.toString();
    }

}
