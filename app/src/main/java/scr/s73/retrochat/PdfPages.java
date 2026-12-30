package scr.s73.retrochat;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Kept separate so devices older than API 21 never load PdfRenderer. */
@TargetApi(21)
class PdfPages {
    static List<Bitmap> render(String path, int limit, int max) throws Exception {
        List<Bitmap> out = new ArrayList<Bitmap>();
        ParcelFileDescriptor fd = ParcelFileDescriptor.open(new File(path), ParcelFileDescriptor.MODE_READ_ONLY);
        try {
            PdfRenderer doc = new PdfRenderer(fd);
            try {
                for (int i = 0; i < Math.min(limit, doc.getPageCount()); i++) {
                    PdfRenderer.Page page = doc.openPage(i);
                    float scale = Math.min(1f, max / (float) Math.max(page.getWidth(), page.getHeight()));
                    Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(page.getWidth() * scale)),
                        Math.max(1, Math.round(page.getHeight() * scale)), Bitmap.Config.ARGB_8888);
                    b.eraseColor(Color.WHITE);
                    page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    page.close();
                    out.add(b);
                }
            } finally { doc.close(); }
        } finally {
            try { fd.close(); } catch (Exception ignored) {}
        }
        return out;
    }
}
