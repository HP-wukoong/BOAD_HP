package vn.hp.bskey;

final class Emoji {
    static final String[] TAB_ICONS = {"🕘", "😀", "👋", "❤️", "🐶", "🍜", "⚽", "🚗", "💡", "🔣"};
    static final String[][] CATS = {
        {},
        split("😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👻 👽 🤖"),
        split("👋 🤚 🖐️ ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💅 💪 🦵 🦶 👂 👃 🧠 👀 👁️ 👅 👄 👶 🧒 👦 👧 🧑 👨 👩 🧓 👴 👵 🙋 🙇 🤦 🤷 💃 🕺 👫 👪"),
        split("❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 💋 💯 💢 💥 💫 💦 💨 🔥 ✨ ⭐ 🌟 💤 🎉 🎊 🎁 🎈 🎂 🌹 🌸 💐"),
        split("🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐔 🐧 🐦 🐤 🦆 🦅 🦉 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐢 🐍 🐙 🦑 🦀 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐘 🐃 🐄 🐖 🐐 🐓 🐕 🐈 🌵 🌲 🌴 🌱 🍀 🍁 🍂 🌺 🌻 🌼 🌙 ☀️ ⛅ 🌧️ ⛈️ ❄️ 🌈"),
        split("🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍘 🥢 🍞 🥖 🥐 🧀 🍳 🥚 🥓 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🌮 🥗 🍝 🍦 🍰 🎂 🍩 🍪 🍫 🍬 🍭 🍯 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🥭 🍍 🥥 🥑 🍅 🌶️ 🌽 🥕 ☕ 🍵 🧋 🥤 🍺 🍻 🥂 🍷 🍹"),
        split("⚽ 🏀 🏈 ⚾ 🎾 🏐 🏓 🏸 🥊 🥋 ⛳ 🎣 🎽 🎿 🏆 🥇 🥈 🥉 🏅 🎮 🕹️ 🎲 🧩 ♟️ 🎯 🎳 🎤 🎧 🎸 🎹 🥁 🎺 🎻 🎬 🎨 🏃 🚴 🏊 🧘 🏋️"),
        split("🚗 🚕 🚙 🚌 🏎️ 🚓 🚑 🚒 🚚 🛵 🏍️ 🚲 🛴 🚨 🚦 ⛽ 🚧 🚢 ⛵ 🚤 ✈️ 🚁 🚀 🛸 🚂 🚆 🚇 🏠 🏡 🏢 🏥 🏦 🏨 🏫 🏪 🏛️ ⛪ 🕌 🗼 🗽 🏖️ 🏝️ ⛰️ 🌋 🗺️ 🧭 🇻🇳"),
        split("💡 📱 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💾 💿 📷 📹 🎥 📺 📻 ⏰ ⌛ 🔋 🔌 💰 💵 💳 💎 🔧 🔨 🛠️ ⚙️ 🔑 🔒 🔓 🚪 🛏️ 🛋️ 🚿 🧹 🧺 🧻 🎒 👓 🕶️ 👔 👕 👖 👗 👟 👠 👑 💍 📚 📖 ✏️ 📝 📌 📎 ✂️ 📅 📈 📉 📦 ✉️ 📞"),
        split("✅ ☑️ ✔️ ❌ ❎ ➕ ➖ ➗ ✖️ ❓ ❔ ❗ ❕ ‼️ ⁉️ 💲 ♻️ ⚠️ 🚫 ⛔ 🔞 🆗 🆕 🆒 🆓 🔝 🔙 ⬆️ ⬇️ ⬅️ ➡️ ↩️ ↪️ 🔄 ▶️ ⏸️ ⏹️ ⏺️ ⏩ ⏪ 🔀 🔁 🔊 🔇 🔔 🔕 📣 💬 💭 🕐 ♈ ♉ ♊ ♋ ♌ ♍ ♎ ♏ ♐ ♑ ♒ ♓ 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪")
    };
    static String[] split(String s) { return s.trim().split("\\s+"); }

    // ---- bo emoji 3D Fluent (Microsoft, giay phep MIT) - chi la hinh hien thi, chu gui di van la emoji Unicode ----
    static boolean use3d = true;
    private static final android.util.LruCache<String, android.graphics.Bitmap> C3 = new android.util.LruCache<String, android.graphics.Bitmap>(6 * 1024 * 1024) {
        @Override protected int sizeOf(String k, android.graphics.Bitmap b) { return b.getByteCount(); }
    };
    private static final java.util.Set<String> NO3 = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    private static java.util.HashSet<String> have;

    static String key(String e) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < e.length(); ) {
            int cp = e.codePointAt(i); i += Character.charCount(cp);
            if (cp == 0xFE0F) continue;
            if (sb.length() > 0) sb.append('_');
            sb.append(Integer.toHexString(cp));
        }
        return sb.toString();
    }

    /** null neu chua co trong cache (budget = so lan giai ma con duoc phep trong khung hinh nay) */
    static android.graphics.Bitmap img3d(android.content.res.AssetManager am, String e, int[] budget) {
        if (!use3d || e == null) return null;
        android.graphics.Bitmap b = C3.get(e);
        if (b != null || NO3.contains(e)) return b;
        synchronized (Emoji.class) {
            if (have == null) {
                have = new java.util.HashSet<String>();
                try { String[] fs = am.list("emoji3d"); if (fs != null) for (String f : fs) have.add(f); } catch (Throwable ignored) { }
            }
        }
        String f = key(e) + ".webp";
        if (!have.contains(f)) { NO3.add(e); return null; }
        if (budget != null) { if (budget[0] <= 0) return null; budget[0]--; }
        try {
            java.io.InputStream in = am.open("emoji3d/" + f);
            b = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
        } catch (Throwable t) { b = null; }
        if (b == null) NO3.add(e); else C3.put(e, b);
        return b;
    }

    /** co file 3D nhung chua nap vao bo nho */
    static boolean has3dPending(String e) {
        if (!use3d || have == null || NO3.contains(e)) return false;
        return C3.get(e) == null && have.contains(key(e) + ".webp");
    }

    static boolean has3d(android.content.res.AssetManager am, String e) {
        if (!use3d) return false;
        if (C3.get(e) != null) return true;
        if (NO3.contains(e)) return false;
        img3d(am, e, new int[]{0});
        return !NO3.contains(e);
    }
}
