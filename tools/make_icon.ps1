param(
  [string]$Source = "E:\User\Desktop\Gemini_Generated_Image_wd1eobwd1eobwd1e.jpg",
  [string]$Res = "$PSScriptRoot\..\app\src\main\res"
)

Add-Type -AssemblyName System.Drawing

$code = @'
using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.IO;

public static class IconMaker
{
    public static string Run(string srcPath, string resDir)
    {
        using (var src = new Bitmap(srcPath))
        {
            int w = src.Width, h = src.Height;
            var bmp = new Bitmap(w, h, PixelFormat.Format32bppArgb);
            using (var g = Graphics.FromImage(bmp))
            {
                g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                g.DrawImage(src, 0, 0, w, h);
            }

            // Flood fill the white surround starting at the four corners so only the
            // artwork itself survives; the white lettering is enclosed and stays.
            var rect = new Rectangle(0, 0, w, h);
            var data = bmp.LockBits(rect, ImageLockMode.ReadWrite, PixelFormat.Format32bppArgb);
            int stride = data.Stride;
            var bytes = new byte[stride * h];
            System.Runtime.InteropServices.Marshal.Copy(data.Scan0, bytes, 0, bytes.Length);

            var seen = new bool[w * h];
            var stack = new System.Collections.Generic.Stack<int>();
            foreach (var seed in new[] { 0, w - 1, (h - 1) * w, h * w - 1 })
                stack.Push(seed);

            while (stack.Count > 0)
            {
                int idx = stack.Pop();
                if (seen[idx]) continue;
                seen[idx] = true;
                int x = idx % w, y = idx / w;
                int off = y * stride + x * 4;
                byte b = bytes[off], gg = bytes[off + 1], r = bytes[off + 2];
                if (r < 230 || gg < 230 || b < 230) continue;
                bytes[off + 3] = 0;
                if (x > 0) stack.Push(idx - 1);
                if (x < w - 1) stack.Push(idx + 1);
                if (y > 0) stack.Push(idx - w);
                if (y < h - 1) stack.Push(idx + w);
            }

            // The fill leaves a pale anti-aliased rim where white met green. Turn those
            // pixels into the green they were covering, keeping their coverage as alpha,
            // so the icon has no white halo on a coloured wallpaper.
            for (int pass = 0; pass < 2; pass++)
            {
                var edge = new System.Collections.Generic.List<int>();
                for (int y = 1; y < h - 1; y++)
                    for (int x = 1; x < w - 1; x++)
                    {
                        int off = y * stride + x * 4;
                        if (bytes[off + 3] == 0) continue;
                        bool nearClear =
                            bytes[off - 4 + 3] == 0 || bytes[off + 4 + 3] == 0 ||
                            bytes[off - stride + 3] == 0 || bytes[off + stride + 3] == 0;
                        if (nearClear) edge.Add(off);
                    }
                if (edge.Count == 0) break;
                foreach (int off in edge)
                {
                    double a = (255.0 - bytes[off + 2]) / (255.0 - 66.0);
                    if (a < 0) a = 0; if (a > 1) a = 1;
                    bytes[off + 2] = 66;
                    bytes[off + 1] = 190;
                    bytes[off] = 78;
                    bytes[off + 3] = (byte)Math.Round(a * 255);
                }
            }
            System.Runtime.InteropServices.Marshal.Copy(bytes, 0, data.Scan0, bytes.Length);
            bmp.UnlockBits(data);

            // Bounding box of what is left that is still bright: the wordmark. The scan
            // stays clear of the outer edge, where the artwork's own rim lives.
            int margin = w / 10;
            int minX = w, minY = h, maxX = -1, maxY = -1;
            for (int y = margin; y < h - margin; y++)
            {
                for (int x = margin; x < w - margin; x++)
                {
                    Color c = bmp.GetPixel(x, y);
                    if (c.A > 128 && c.R > 200 && c.G > 200 && c.B > 200)
                    {
                        if (x < minX) minX = x;
                        if (x > maxX) maxX = x;
                        if (y < minY) minY = y;
                        if (y > maxY) maxY = y;
                    }
                }
            }
            if (maxX < 0) { minX = 0; minY = 0; maxX = w - 1; maxY = h - 1; }
            var textRect = Rectangle.FromLTRB(minX, minY, maxX + 1, maxY + 1);

            // Background green: sample inside the shape, away from the lettering.
            long sr = 0, sg = 0, sb = 0; int n = 0;
            foreach (var p in new[] { new Point((int)(w * 0.06), h / 2), new Point((int)(w * 0.94), h / 2),
                                      new Point(w / 2, (int)(h * 0.10)), new Point(w / 2, (int)(h * 0.90)) })
            {
                Color c = bmp.GetPixel(p.X, p.Y);
                if (c.A > 0) { sr += c.R; sg += c.G; sb += c.B; n++; }
            }
            Color bg = n > 0 ? Color.FromArgb((int)(sr / n), (int)(sg / n), (int)(sb / n)) : Color.FromArgb(0x3D, 0xC1, 0x4F);

            int[] sizes = { 48, 72, 96, 144, 192 };
            string[] buckets = { "mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi" };
            for (int i = 0; i < sizes.Length; i++)
            {
                string dir = Path.Combine(resDir, "mipmap-" + buckets[i]);
                Directory.CreateDirectory(dir);
                using (var icon = new Bitmap(sizes[i], sizes[i], PixelFormat.Format32bppArgb))
                using (var g = Graphics.FromImage(icon))
                {
                    g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                    g.SmoothingMode = SmoothingMode.HighQuality;
                    g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                    g.DrawImage(bmp, new Rectangle(0, 0, sizes[i], sizes[i]));
                    icon.Save(Path.Combine(dir, "ic_launcher.png"), ImageFormat.Png);
                }

                using (var icon = new Bitmap(sizes[i], sizes[i], PixelFormat.Format32bppArgb))
                using (var g = Graphics.FromImage(icon))
                {
                    g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                    g.SmoothingMode = SmoothingMode.HighQuality;
                    g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                    using (var path = new GraphicsPath())
                    {
                        path.AddEllipse(0, 0, sizes[i], sizes[i]);
                        g.SetClip(path);
                        g.DrawImage(bmp, new Rectangle(0, 0, sizes[i], sizes[i]));
                    }
                    icon.Save(Path.Combine(dir, "ic_launcher_round.png"), ImageFormat.Png);
                }
            }

            // Adaptive foreground: the wordmark alone, centred in the 108dp safe zone.
            // The lettering is lifted off its green plate so the plate's edge cannot show
            // against the flat background layer.
            using (var text = new Bitmap(textRect.Width, textRect.Height, PixelFormat.Format32bppArgb))
            {
                for (int y = 0; y < text.Height; y++)
                    for (int x = 0; x < text.Width; x++)
                    {
                        Color c = bmp.GetPixel(textRect.X + x, textRect.Y + y);
                        double a = (c.R - 95.0) / 160.0;
                        if (a < 0) a = 0; if (a > 1) a = 1;
                        text.SetPixel(x, y, Color.FromArgb((int)Math.Round(a * 255), 255, 255, 255));
                    }

                const int canvas = 432;
                using (var fg = new Bitmap(canvas, canvas, PixelFormat.Format32bppArgb))
                using (var g = Graphics.FromImage(fg))
                {
                    g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                    g.SmoothingMode = SmoothingMode.HighQuality;
                    g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                    double target = canvas * 0.58;
                    double scale = Math.Min(target / text.Width, target / text.Height);
                    int dw = (int)Math.Round(text.Width * scale);
                    int dh = (int)Math.Round(text.Height * scale);
                    g.DrawImage(text, new Rectangle((canvas - dw) / 2, (canvas - dh) / 2, dw, dh));
                    string nodpi = Path.Combine(resDir, "drawable-nodpi");
                    Directory.CreateDirectory(nodpi);
                    fg.Save(Path.Combine(nodpi, "ic_launcher_foreground.png"), ImageFormat.Png);
                }
            }

            return string.Format("#FF{0:X2}{1:X2}{2:X2}", bg.R, bg.G, bg.B);
        }
    }
}
'@

Add-Type -TypeDefinition $code -ReferencedAssemblies System.Drawing

$bgColor = [IconMaker]::Run($Source, (Resolve-Path $Res).Path)
Write-Output "Background color: $bgColor"
