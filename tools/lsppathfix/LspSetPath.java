import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class LspSetPath {
    private static final String DB = "/data/adb/lspd/config/modules_config.db";

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("usage: LspSetPath <pkg> <apkPath>");
            return;
        }
        SQLiteDatabase db = SQLiteDatabase.openDatabase(DB, null, SQLiteDatabase.OPEN_READWRITE);
        db.execSQL("UPDATE modules SET apk_path=? WHERE module_pkg_name=?",
                new Object[]{args[1], args[0]});
        Cursor c = db.rawQuery("SELECT module_pkg_name, apk_path FROM modules", null);
        while (c.moveToNext()) {
            System.out.println("  " + c.getString(0) + " -> " + c.getString(1));
        }
        c.close();
        db.close();
    }
}
