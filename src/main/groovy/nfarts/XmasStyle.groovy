package nfarts

import groovy.transform.CompileStatic

/**
 * The run as a Christmas tree in the snow, one bauble per task. See `docs/styles.md`.
 */
@CompileStatic
class XmasStyle implements Style {

    final String defaultPalette = 'xmas'

    private static record Tier(double apex, double y1, double left, double right, List<String> processes) {}
    private static final int FLAKES = 160
    private static final int ROWS = 10
    // from deep inside the tree to the tips
    private static final List<String> GREENS = ['#0f3a20', '#165030', '#1f6639', '#2b7a44', '#3d8f50', '#55a462']
    private static final String SNOW = '#ffffff'

    @Override
    void draw(Run run, Canvas canvas, Palette palette, Random random) {
        final double w = canvas.width, h = canvas.height
        final size = canvas.size
        final cx = w / 2d
        final top = h * 0.1d, base = h * 0.84d, half = size * 0.36d

        for( int i = 0; i < FLAKES; i++ )
            canvas.circle(random.nextDouble() * w, random.nextDouble() * h, size * (0.002d + 0.004d * random.nextDouble()), SNOW, 0.3d + 0.6d * random.nextDouble())

        // a tier per slice of processes, 3 to 6, or one per process when fewer
        final p = run.processes.size()
        final tiers = Math.min(p, Math.max(3, Math.min(6, (int) Math.round(Math.sqrt(p)) + 1)))

        // the star sums up the run: a point per process, bigger with more tasks, and a glow behind the tree, a ring per tier, dimmed by failures
        final radius = size * (0.03d + 0.008d * Math.log10(run.tiles.size()))
        final ok = run.tiles.count { TaskTile it -> it.status() != Status.FAILED } / (double) run.tiles.size()
        for( int g = tiers; g >= 1; g-- )
            canvas.circle(cx, top, radius * (1 + 1.8d * g / tiers), '#fff3b0', 0.4d / tiers * ok * ok)

        // the trunk stands in the snow
        canvas.polygon([cx - size * 0.03d, base + size * 0.06d, cx + size * 0.03d, base + size * 0.06d, cx + size * 0.03d, base - size * 0.02d, cx - size * 0.03d, base - size * 0.02d] as double[], '#5a3a1e', 1d)

        // snow on the ground, a gentle wave
        final ground = [0d, h] as List<Double>
        for( int i = 0; i <= 12; i++ )
            ground.addAll([w * i / 12d, base + size * (0.02d + 0.015d * Math.sin(i * 1.3d + random.nextDouble()))])
        ground.addAll([w, h])
        canvas.polygon(ground as double[], SNOW, 1d)

        // each tier is a slice of the processes, in start order from the top
        final List<List<String>> slices = (0..<tiers).collect { [] as List<String> }
        run.processes.eachWithIndex { String process, int r -> slices[(int) (r * tiers / p)] << process }
        final tasks = slices.collect { List<String> s -> s.sum { String it -> run.tasksOf(it).size() } as int }
        final compute = run.processes.collectEntries { String it -> [it, run.tasksOf(it).sum { TaskTile t -> t.duration() } as long] } as Map<String, Long>
        final heaviest = Math.max(1L, compute.values().max() as long)
        final List<Tier> layout = []
        final band = (base - top) / tiers
        for( int i = 0; i < tiers; i++ ) {
            final y1 = top + band * (i + 1)
            final apex = i == 0 ? top : y1 - band * 1.7d
            // wider at the bottom, and wider still for a tier with many tasks
            final hw = half * (0.35d + 0.65d * (i + 1) / tiers) * (0.65d + 0.35d * tasks[i] / (double) tasks.max())
            layout << new Tier(apex, y1, hw * (0.88d + 0.24d * random.nextDouble()), hw * (0.88d + 0.24d * random.nextDouble()), slices[i])
        }
        // points along the branches where baubles can hang, per tier
        final List<List<double[]>> hooks = layout.collect { [] as List<double[]> }
        // drawn from the bottom up, so each tier overlaps the one below
        for( int i = tiers - 1; i >= 0; i-- ) {
            final t = layout[i]
            final k = t.processes().size()
            // shade inside the boughs, so gaps between needles look deep
            final inner = t.y1() - (t.y1() - t.apex()) * 0.12d
            canvas.polygon([cx, t.apex() + (t.y1() - t.apex()) * 0.1d, cx + t.right() * 0.55d, inner, cx - t.left() * 0.55d, inner] as double[], '#0b2615', 1d)
            for( int r = ROWS - 1; r >= 0; r-- ) {
                final f = (r + 0.6d) / ROWS
                final y = t.apex() + (t.y1() - t.apex()) * f
                for( int side : [-1, 1] ) {
                    // each process has its own branches, reaching further with its compute time
                    final process = t.processes()[(r * 2 + (side > 0 ? 1 : 0)) % k]
                    final reach = (side > 0 ? t.right() : t.left()) * f * (0.7d + 0.4d * Math.sqrt(compute[process] / (double) heaviest)) * (0.9d + 0.2d * random.nextDouble())
                    bough(canvas, cx, y, side * reach, reach * (0.12d + 0.2d * random.nextDouble()), size, (double) i / tiers, random, hooks[i])
                }
                // tufts facing the viewer fill the middle
                for( int j = 0; j < 2; j++ ) {
                    final x = cx + (random.nextDouble() * 2 - 1) * Math.min(t.left(), t.right()) * f * 0.6d
                    bough(canvas, x, y, (random.nextDouble() * 2 - 1) * size * 0.03d, size * 0.02d, size, (double) i / tiers, random, null)
                }
            }
        }

        // baubles hang from the branches of their process's tier, lower the later they start
        final n = run.tiles.size()
        final most = Math.max(size * 0.006d, Math.min(size * 0.022d, Math.sqrt(half * (base - top) / n) * 0.45d))
        layout.eachWithIndex { Tier t, int i ->
            // top to bottom, loosely, so a process spreads over several branches
            final spread = (t.y1() - t.apex()) * 0.15d
            final spots = hooks[i].collect { double[] hook -> [hook[1] + random.nextGaussian() * spread, hook] }.sort { List it -> it[0] as double }.collect { List it -> it[1] as double[] }
            final mine = run.tiles.findAll { TaskTile it -> it.process() in t.processes() }
            mine.eachWithIndex { TaskTile tile, int q ->
                final at = (q + 0.5d) / mine.size() + random.nextGaussian() * 0.05d
                final hook = spots[Math.min(spots.size() - 1, Math.max(0, (int) (at * spots.size())))]
                final x = hook[0], y = hook[1] + size * (0.004d + 0.03d * run.duration(tile))
                canvas.polyline([x, hook[1], x, y] as double[], Math.max(0.5d, size * 0.001d), '#d9d9d9', 0.6d)
                if( tile.status() != Status.FAILED )
                    canvas.circle(x, y, most * (0.4d + 0.6d * run.memory(tile)), run.color(tile, palette), tile.status().opacity)
            }
        }

        canvas.polygon(star(cx, top, radius, Math.min(12, Math.max(5, run.processes.size()))), '#f4c430', 1d)
    }

    /** a branch reaching dx out and drooping by droop at its tip, covered in needles, with snow on some */
    private static void bough(Canvas canvas, double x0, double y0, double dx, double droop, int size, double depth, Random random, List<double[]> hooks) {
        final reach = Math.abs(dx)
        final points = new double[16]
        for( int q = 0; q < 8; q++ ) {
            final t = q / 7d
            points[2 * q] = x0 + dx * t
            points[2 * q + 1] = y0 - reach * 0.1d * t + droop * t * t
        }
        canvas.polyline(points, Math.max(0.8d, size * 0.003d), '#2a1d12', 0.7d)
        final needles = Math.max(3, (int) (reach / (size * 0.008d)))
        for( int q = 0; q < needles; q++ ) {
            final t = 0.1d + 0.9d * (q + random.nextDouble()) / needles
            final px = x0 + dx * t, py = y0 - reach * 0.1d * t + droop * t * t
            // along the branch, then bent down by gravity
            final tx = Math.signum(dx) ?: 1d, ty = (-reach * 0.1d + 2 * droop * t) / Math.max(1d, reach)
            if( hooks != null && t > 0.35d )
                hooks << ([px, py] as double[])
            final shade = Math.min(GREENS.size() - 1, (int) ((0.25d + 0.55d * t + 0.3d * random.nextDouble() - 0.2d * depth) * GREENS.size()))
            for( int s : [-1, 1] ) {
                final a = Math.toRadians(35 + 25 * random.nextDouble()) * s
                final nx = tx * Math.cos(a) - ty * Math.sin(a), ny = tx * Math.sin(a) + ty * Math.cos(a) + 0.5d
                final len = size * (0.014d + 0.012d * random.nextDouble()) * (0.6d + 0.4d * t) / Math.hypot(nx, ny)
                canvas.polyline([px, py, px + nx * len, py + ny * len] as double[], Math.max(0.8d, size * 0.003d), GREENS[Math.max(0, shade)], 0.85d)
            }
        }
        if( reach > size * 0.05d && random.nextDouble() < 0.3d ) {
            final snow = new double[8]
            for( int q = 0; q < 4; q++ ) {
                final t = 0.55d + 0.1d * q
                snow[2 * q] = x0 + dx * t
                snow[2 * q + 1] = y0 - reach * 0.1d * t + droop * t * t - size * 0.003d
            }
            canvas.polyline(snow, size * 0.005d, SNOW, 0.85d)
        }
    }

    private static double[] star(double cx, double cy, double r, int tips) {
        final points = new double[4 * tips]
        for( int k = 0; k < 2 * tips; k++ ) {
            final a = Math.PI * k / tips - Math.PI / 2
            final rr = k % 2 ? r * 0.45d : r
            points[2 * k] = cx + rr * Math.cos(a)
            points[2 * k + 1] = cy + rr * Math.sin(a)
        }
        return points
    }
}
