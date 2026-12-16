import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class FixLspPath {
    private static final String DB = "/data/adb/lspd/config/modules_config.db";

    public static void main(String[] args) throws Exception {
        String pkg = "com.mcode.hyperfreeform";
        SQLiteDatabase db = SQLiteDatabase.openDatabase(DB, null,
                SQLiteDatabase.OPEN_READWRITE);
        dump(db, "SELECT module_pkg_name, user_id, enabled, scope_request_blocked FROM modules_state");
        dump(db, "SELECT module_pkg_name, app_pkg_name, user_id FROM scope");
        if (args.length > 1 && args[1].equals("fix")) {
            db.execSQL("UPDATE modules_state SET enabled=1 WHERE module_pkg_name=?",
                    new Object[]{pkg});
            System.out.println("enabled=1 forced");
            db.execSQL("INSERT OR REPLACE INTO scope (module_pkg_name, app_pkg_name, user_id) "
                    + "VALUES (?,?,0)", new Object[]{pkg, "com.android.systemui"});
            db.execSQL("INSERT OR REPLACE INTO scope (module_pkg_name, app_pkg_name, user_id) "
                    + "VALUES (?,?,0)", new Object[]{pkg, "com.miui.home"});
            db.execSQL("INSERT OR REPLACE INTO scope (module_pkg_name, app_pkg_name, user_id) "
                    + "VALUES (?,?,0)", new Object[]{pkg, "system"});
            System.out.println("scope restored");
            dump(db, "SELECT module_pkg_name, user_id, enabled, scope_request_blocked FROM modules_state");
            dump(db, "SELECT module_pkg_name, app_pkg_name, user_id FROM scope");
        }
        db.close();
    }

    private static void dump(SQLiteDatabase db, String sql) {
        Cursor c = db.rawQuery(sql, null);
        System.out.println("== " + sql);
        while (c.moveToNext()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < c.getColumnCount(); i++) {
                sb.append(c.getString(i)).append(" | ");
            }
            System.out.println("  " + sb);
        }
        c.close();
    }
}
