import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.Arrays;

public class LspSql {
    private static final String DB = "/data/adb/lspd/config/modules_config.db";

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.out.println("usage: LspSql <sql> [params...]");
            return;
        }
        SQLiteDatabase db = SQLiteDatabase.openDatabase(DB, null, SQLiteDatabase.OPEN_READWRITE);
        Object[] params = args.length > 1 ? Arrays.copyOfRange(args, 1, args.length) : null;
        db.execSQL(args[0], params);
        Cursor c = db.rawQuery("SELECT module_pkg_name, app_pkg_name FROM scope", null);
        System.out.println("== scope");
        while (c.moveToNext()) {
            System.out.println("  " + c.getString(0) + " | " + c.getString(1));
        }
        c.close();
        db.close();
    }
}
