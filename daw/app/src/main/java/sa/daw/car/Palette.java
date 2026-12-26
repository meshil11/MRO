package sa.daw.car;

final class Palette {
    static final int ACCENT = 0xFFE0A84E;
    final int back, card, text, dim;
    private Palette(int back, int card, int text, int dim) { this.back = back; this.card = card; this.text = text; this.dim = dim; }
    static final Palette DAY = new Palette(0xFF0E1512, 0xFF1A2620, 0xFFF4EFE4, 0xFFAAB8B0);
    static final Palette NIGHT = new Palette(0xFF050807, 0xFF0E1511, 0xFFB9B2A2, 0xFF84928A);
}
