package vn.hp.bskey;

import java.io.DataInputStream;
import java.io.InputStream;
import java.util.HashMap;

/**
 * Mo hinh no-ron nho them dau tieng Viet (GRU 2 chieu, ~2,7 trieu tham so, luong tu 8 bit, chay offline).
 * Doc ca chuoi tu khong dau (ca tu phia truoc lan phia sau) va cho diem tung cach viet co dau.
 * Dung chung bo tu vung voi NgramLM (cung chi so). Huan luyen: tools/lm/train_nn.py.
 */
final class NeuralDiac {
    final int S, E, H, V;
    private final HashMap<String, Integer> sid = new HashMap<String, Integer>();
    private final byte[] ein; private final float[] einS;
    private final float[] fw, fb, bw, bb, pw, pb;
    private final byte[] eout; private final float[] eoutS; private final float[] bout;

    NeuralDiac(InputStream raw) throws Exception {
        DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw, 1 << 16));
        byte[] mg = new byte[4]; in.readFully(mg);
        if (mg[0] != 'V' || mg[1] != 'N' || mg[2] != 'D' || mg[3] != '1') throw new Exception("sai dinh dang");
        S = le32(in); E = le32(in); H = le32(in); V = le32(in);
        byte[] buf = new byte[256];
        for (int i = 0; i < S; i++) { int n = in.readUnsignedByte(); in.readFully(buf, 0, n); String s = new String(buf, 0, n, "UTF-8"); if (!sid.containsKey(s)) sid.put(s, i); }
        ein = new byte[S * E]; einS = floats(in, S); in.readFully(ein);
        fw = floats(in, (E + H) * 3 * H); fb = floats(in, 3 * H);
        bw = floats(in, (E + H) * 3 * H); bb = floats(in, 3 * H);
        pw = floats(in, 2 * H * E); pb = floats(in, E);
        eout = new byte[V * E]; eoutS = floats(in, V); in.readFully(eout);
        bout = floats(in, V);
        in.close();
    }

    private static int le32(DataInputStream in) throws Exception {
        int a = in.readUnsignedByte(), b = in.readUnsignedByte(), c = in.readUnsignedByte(), d = in.readUnsignedByte();
        return a | (b << 8) | (c << 16) | (d << 24);
    }
    private static float[] floats(DataInputStream in, int n) throws Exception {
        byte[] b = new byte[n * 4]; in.readFully(b);
        float[] r = new float[n];
        java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(r);
        return r;
    }

    private int idOf(String plain) {
        boolean dig = plain.length() > 0;
        for (int i = 0; i < plain.length(); i++) if (!Character.isDigit(plain.charAt(i))) { dig = false; break; }
        if (dig) return 2;
        Integer i = sid.get(plain);
        return i == null ? 1 : i;
    }

    private static float sig(float x) { return 1f / (1f + (float) Math.exp(-x)); }

    private void cell(float[] W, float[] b, float[] x, float[] h, float[] out, float[] tmp) {
        int G = 3 * H, IN = E + H;
        // cong r, u tu [x, h]
        for (int j = 0; j < 2 * H; j++) tmp[j] = b[j];
        for (int i = 0; i < IN; i++) {
            float v = i < E ? x[i] : h[i - E];
            if (v == 0) continue;
            int o = i * G;
            for (int j = 0; j < 2 * H; j++) tmp[j] += v * W[o + j];
        }
        // ung vien tu [x, r*h]
        float[] c = new float[H];
        for (int j = 0; j < H; j++) c[j] = b[2 * H + j];
        for (int i = 0; i < IN; i++) {
            float v = i < E ? x[i] : sig(tmp[i - E]) * h[i - E];
            if (v == 0) continue;
            int o = i * G + 2 * H;
            for (int j = 0; j < H; j++) c[j] += v * W[o + j];
        }
        for (int j = 0; j < H; j++) {
            float u = sig(tmp[H + j]);
            out[j] = u * h[j] + (1 - u) * (float) Math.tanh(c[j]);
        }
    }

    /** vecto truy van cho tung vi tri cua chuoi tu khong dau (da viet thuong, da bo dau) */
    float[][] encode(String[] plain) {
        int n = plain.length;
        float[][] x = new float[n][E];
        for (int t = 0; t < n; t++) {
            int s = idOf(plain[t]); float sc = einS[s]; int o = s * E;
            for (int e = 0; e < E; e++) x[t][e] = ein[o + e] * sc;
        }
        float[][] hf = new float[n][H], hb = new float[n][H];
        float[] h = new float[H], tmp = new float[2 * H];
        for (int t = 0; t < n; t++) { cell(fw, fb, x[t], h, hf[t], tmp); h = hf[t]; }
        h = new float[H];
        for (int t = n - 1; t >= 0; t--) { cell(bw, bb, x[t], h, hb[t], tmp); h = hb[t]; }
        float[][] q = new float[n][E];
        for (int t = 0; t < n; t++) {
            for (int e = 0; e < E; e++) q[t][e] = pb[e];
            for (int i = 0; i < 2 * H; i++) {
                float v = i < H ? hf[t][i] : hb[t][i - H];
                int o = i * E;
                for (int e = 0; e < E; e++) q[t][e] += v * pw[o + e];
            }
            for (int e = 0; e < E; e++) q[t][e] = (float) Math.tanh(q[t][e]);
        }
        return q;
    }

    /** ln P(ung vien | ca chuoi) cho cac id tu vung trong cs (chuan hoa trong tap ung vien) */
    float[] score(float[] q, int[] cs) {
        float[] r = new float[cs.length]; float mx = -1e30f;
        for (int k = 0; k < cs.length; k++) {
            int w = cs[k];
            if (w < 0 || w >= V) { r[k] = -30; continue; }
            float s = bout[w], sc = eoutS[w]; int o = w * E;
            float d = 0;
            for (int e = 0; e < E; e++) d += q[e] * eout[o + e];
            s += d * sc;
            r[k] = s; if (s > mx) mx = s;
        }
        double z = 0; for (float v : r) z += Math.exp(v - mx);
        float lz = mx + (float) Math.log(z);
        for (int k = 0; k < r.length; k++) r[k] -= lz;
        return r;
    }
}
