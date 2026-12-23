package vn.edu.course.studytalk.ui.chat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import vn.edu.course.studytalk.R;

/** Rasterize only one small vector tile per room view, independent of scroll position. */
final class ChatPaper {
    private ChatPaper() {}

    static Drawable create(Context context) {
        Drawable icon = androidx.appcompat.content.res.AppCompatResources.getDrawable(context, R.drawable.study_tile);
        int width = icon.getIntrinsicWidth(), height = icon.getIntrinsicHeight();
        Bitmap tile = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        int wall = context.getColor(R.color.study_chat_wall);
        tile.eraseColor(wall);
        // The tile has a solid base. Avoid blending the entire scrolling viewport.
        if (android.graphics.Color.alpha(wall) == 255) tile.setHasAlpha(false);
        icon.setBounds(0, 0, width, height);
        icon.draw(new Canvas(tile));
        BitmapDrawable paper = new BitmapDrawable(context.getResources(), tile);
        paper.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return paper;
    }
}
