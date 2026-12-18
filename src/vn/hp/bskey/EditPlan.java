package vn.hp.bskey;

/**
 * Logic thuan (khong phu thuoc Android) cua viec sua chu trong o nhap - tach ra de kiem thu
 * bang bo gia lap "app kho" (test/AppSimT): Shopee, Termux, ChatGPT...
 */
final class EditPlan {
    private EditPlan() { }

    /** o "TYPE_NULL" (Termux, mot so game): chi nhan phim that (KeyEvent), khong nhan lenh sua chu */
    static boolean fieldNull(int inputType, int initialSelStart) {
        int cls = inputType & 0xF;   // InputType.TYPE_MASK_CLASS
        return cls == 0 && (inputType == 0 || initialSelStart < 0);
    }

    /** so ky tu chung o dau giua chu dang hien va chu moi */
    static int common(String shown, String nw) {
        int p0 = 0, m = Math.min(shown.length(), nw.length());
        while (p0 < m && shown.charAt(p0) == nw.charAt(p0)) p0++;
        return p0;
    }
}
