import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class LspDump {
    private static final String DB = "/data/adb/lspd/config/modules_config.db";

    public static void main(String[] args) throws Exception {
        SQLiteDatabase db = SQLiteDatabase.openDatabase(DB, null, SQLiteDatabase.OPEN_READONLY);
        dump(db, "SELECT name FROM sqlite_master WHERE type='table'");
        dump(db, "SELECT * FROM modules");
        dump(db, "SELECT module_pkg_name, user_id, enabled FROM modules_state");
        db.close();
    }

    private static void dump(SQLiteDatabase db, String sql) {
        try {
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
        } catch (Throwable t) {
            System.out.println("  !! " + sql + " -> " + t);
        }
    }
}
