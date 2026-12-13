
package ir.farawebyar.gapane.ui.components;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import android.text.InputType;

import ir.farawebyar.gapane.AppFont;

public class Ui {

    public static final int BLUE = Color.rgb(34,158,217);
    public static final int DARK = Color.rgb(22,138,196);
    public static final int BG = Color.rgb(232,240,246);
    public static final int TEXT = Color.rgb(30,48,58);
    public static final int MUTED = Color.rgb(105,125,135);
    public static final int TEAL = Color.rgb(72,185,225);

    public static TextView text(Context c, String value, int size, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(TEXT);
        t.setGravity(Gravity.RIGHT);
        t.setPadding(4,5,4,5);
        t.setTypeface(bold ? AppFont.bold(c) : AppFont.regular(c));
        return t;
    }

    public static TextView label(Context c, String value, int size, int color, boolean bold) {
        TextView t = text(c,value,size,bold);
        t.setTextColor(color);
        return t;
    }

    public static GradientDrawable bg(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    public static Button button(Context c, String value) {
        Button b = new Button(c);
        b.setText(value);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(AppFont.bold(c), Typeface.NORMAL);
        return b;
    }

    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(16,12,16,12);
        l.setBackground(bg(Color.WHITE,22));
        l.setElevation(2);
        return l;
    }

    public static EditText field(Context c, String hint, boolean secret) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setTypeface(AppFont.regular(c));

        if(secret) {
            e.setInputType(
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD
            );
        }

        e.setPadding(14,8,14,8);
        e.setBackground(bg(Color.WHITE,16));
        return e;
    }

    public static void space(LinearLayout parent, int h) {
        View v = new View(parent.getContext());
        parent.addView(v,new LinearLayout.LayoutParams(1,h));
    }
}
