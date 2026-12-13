
package ir.farawebyar.gapane;

import android.content.Context;
import android.graphics.Typeface;
import androidx.core.content.res.ResourcesCompat;

public class AppFont {

    private static Typeface regular;
    private static Typeface bold;

    public static Typeface regular(Context context) {
        if (regular == null) {
            regular = ResourcesCompat.getFont(
                context,
                R.font.vazirmatn_regular
            );
        }
        return regular;
    }

    public static Typeface bold(Context context) {
        if (bold == null) {
            bold = ResourcesCompat.getFont(
                context,
                R.font.vazirmatn_bold
            );
        }
        return bold;
    }
}
