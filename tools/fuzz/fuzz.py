"""Random display changes, compared picture by picture: the mod on against the mod off.

    python tools/fuzz/fuzz.py [--ver 26.4.1] [--seed 1] [--rounds 40]

Each round teleports, edits, kills, mounts and relights random displays and moves the camera, waits for
everything to settle, and takes a screenshot. The same script is played twice (26.x dev client, off screen,
silent, on a throwaway copy of the world "uertest"). Results, and the commands of every differing round,
go to build/fuzz/<ver>-<seed>/.
"""
import argparse, glob, json, os, random, shutil, subprocess, sys, uuid, zipfile
from PIL import Image, ImageChops

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))

BLOCKS = ['stone', 'redstone_block', 'gold_block', 'glass', 'red_stained_glass', 'blue_stained_glass', 'ice',
          'slime_block', 'oak_stairs', 'oak_fence', 'chest', 'glowstone', 'iron_bars', 'oak_leaves']
ITEMS = ['diamond', 'diamond_sword', 'apple', 'stone', 'shield', 'player_head', 'white_banner', 'bow', 'glass_pane']
TEXTS = ['UER', 'hello world', 'ABCDEFGHIJ', '1234567890', '☆☆☆☆☆', '한글 텍스트', ' ']
# Where a display can be: in front of the camera, above the usual view, and beyond the view range.
NEAR = [(x * 2.5, -58 + y * 2.5, 8) for x in range(-6, 7) for y in range(9)]
ABOVE = [(x * 2.5, -8 + y * 2.5, 8) for x in range(-6, 7) for y in range(3)]
FAR = [(x * 5.0, -55, 100) for x in range(-6, 7)]
HOME = (0, -50, -8, 0, 0)


def generate(seed, rounds, old_states):
    rnd = random.Random(seed)
    lines, rounds_log = [], []
    displays = {}  # id -> {kind, slot, ride}
    free = set(NEAR + ABOVE + FAR)
    lights = []
    count = [0]

    def state(name):
        return '{Name:"minecraft:%s"}' % name if old_states else '"minecraft:%s"' % name

    def take(pool=None):
        if pool is None:
            pool = rnd.choices([NEAR, ABOVE, FAR], [70, 20, 10])[0]
        slot = rnd.choice([s for s in pool if s in free] or [s for s in NEAR + ABOVE + FAR if s in free])
        free.remove(slot)
        return slot

    def pos(s):
        return '%.2f %.2f %.2f' % s

    def of(i):
        return '@e[tag=d%d,limit=1]' % i

    def merge(i, nbt):
        return 'data merge entity %s %s' % (of(i), nbt)

    def transformation():
        s = rnd.choice([0.8, 1.2, 1.7])
        t = [rnd.uniform(-0.4, 0.4), rnd.uniform(-0.4, 0.4), 0]
        q = rnd.choice(['[0f,0f,0f,1f]', '[0f,0.383f,0f,0.924f]', '[0.259f,0f,0f,0.966f]', '[0f,0f,0.707f,0.707f]'])
        return ('transformation:{translation:[%.2ff,%.2ff,%.2ff],left_rotation:%s,scale:[%.1ff,%.1ff,%.1ff],'
                'right_rotation:[0f,0f,0f,1f]}') % (t[0], t[1], t[2], q, s, s, s)

    def summon():
        i = count[0]
        count[0] += 1
        kind = rnd.choices(['block', 'item', 'text'], [60, 20, 20])[0]
        slot = take()
        body = {'block': 'block_state:' + state(rnd.choice(BLOCKS)),
                'item': 'item:{id:"minecraft:%s"}' % rnd.choice(ITEMS),
                'text': 'text:"%s"' % rnd.choice(TEXTS)}[kind]
        displays[i] = {'kind': kind, 'slot': slot, 'ride': False}
        return ['summon %s_display %s {Tags:["d%d","f"],%s,teleport_duration:%d,%s}'
                % (kind, pos(slot), i, body, rnd.choice([0, 1, 1, 3, 20]), transformation())]

    def move(i):
        d = displays[i]
        free.add(d['slot'])
        d['slot'] = take()
        return ['tp %s %s' % (of(i), pos(d['slot']))]

    def operation():
        i = rnd.choice(list(displays))
        d = displays[i]
        kind = d['kind']
        if d['ride']:
            roll = rnd.random()
            if roll < 0.5:  # move the vehicle
                free.add(d['slot'])
                d['slot'] = take()
                return ['tp @e[tag=v%d,limit=1] %s' % (i, pos(d['slot']))]
            if roll < 0.7:
                d['ride'] = False
                return ['ride %s dismount' % of(i), 'kill @e[tag=v%d]' % i] + move(i)
        op = rnd.choices(
            ['move', 'move+data', 'content', 'transform', 'brightness', 'glow', 'range', 'face', 'shadow', 'ride',
             'kill', 'summon', 'light', 'text'],
            [18, 14, 10, 10, 6, 4, 6, 3, 2, 5, 4, 6, 5, 7])[0]
        if d['ride'] and op in ('move', 'move+data'):
            op = 'content'
        if op == 'move':
            return move(i)
        if op == 'move+data':  # the same tick: what a data pack function does
            return move(i) + [merge(i, '{view_range:%.2ff}' % rnd.uniform(0.9, 1.2))]
        if op == 'content' and kind == 'block':
            return [merge(i, '{block_state:%s}' % state(rnd.choice(BLOCKS)))]
        if op == 'content' and kind == 'item':
            return [merge(i, '{item:{id:"minecraft:%s"}}' % rnd.choice(ITEMS))]
        if op in ('content', 'text') and kind == 'text':
            return [merge(i, rnd.choice([
                '{text:"%s"}' % rnd.choice(TEXTS), '{see_through:%db}' % rnd.randint(0, 1),
                '{background:%d}' % rnd.choice([0x40000000, 0, -2130771968, 1090519040]),
                '{text_opacity:%db}' % rnd.choice([-1, 100, 40]), '{line_width:%d}' % rnd.choice([40, 200])]))]
        if op == 'transform':
            return [merge(i, '{start_interpolation:0,interpolation_duration:%d,%s}'
                          % (rnd.choice([0, 1, 5, 20]), transformation()))]
        if op == 'brightness':
            return [rnd.choice(['data remove entity %s brightness' % of(i),
                                merge(i, '{brightness:{block:%d,sky:%d}}' % (rnd.randint(0, 15), rnd.randint(0, 15)))])]
        if op == 'glow':
            return [merge(i, '{Glowing:%db}' % rnd.randint(0, 1))]
        if op == 'range':
            return [merge(i, '{view_range:%.2ff}' % rnd.choice([0.2, 0.45, 1.0, 3.0]))]
        if op == 'face':
            return [merge(i, '{billboard:"%s"}' % rnd.choice(['fixed', 'fixed', 'vertical', 'center']))]
        if op == 'shadow':
            return [merge(i, '{shadow_radius:%.1ff,shadow_strength:1f}' % rnd.choice([0.0, 1.0]))]
        if op == 'ride' and not d['ride']:
            d['ride'] = True
            # A vehicle nothing draws: a spectator sees even an invisible armor stand, through the rider.
            return ['summon interaction %s {Tags:["v%d","f"],width:0f,height:0f}' % (pos(d['slot']), i),
                    'ride %s mount @e[tag=v%d,limit=1]' % (of(i), i)]
        if op == 'kill' and len(displays) > 40:
            free.add(d['slot'])
            del displays[i]
            return ['kill @e[tag=v%d]' % i, 'kill %s' % of(i)]
        if op == 'summon' and len(displays) < 90:
            return summon()
        if op == 'light':
            if lights and rnd.random() < 0.5:
                return ['setblock %d %d %d air' % lights.pop(rnd.randrange(len(lights)))]
            at = (rnd.randint(-15, 15), rnd.randint(-59, -40), 10)
            lights.append(at)
            return ['setblock %d %d %d glowstone' % at]
        return []

    def camera():
        roll = rnd.random()
        if roll < 0.35:
            c = HOME
        elif roll < 0.8:  # only part of the scene on screen: where culling boxes matter
            c = (rnd.randint(-12, 12), rnd.randint(-56, -30), rnd.randint(-10, 2),
                 rnd.randint(-55, 55), rnd.randint(-55, 40))
        elif roll < 0.9:
            c = (0, -30, -70, 0, 5)  # everything out of view range
        else:
            c = (rnd.randint(-12, 12), -50, 75, 0, 0)  # beside the far ones
        return 'tp @a %d %d %d %d %d' % c

    setup = ['gamerule advance_time false', 'gamerule spawn_mobs false', 'time set 6000', 'weather clear',
             'gamemode spectator @a', 'kill @e[type=!player]', 'forceload add -48 -32 48 112',
             'fill -40 -60 8 40 -20 12 air', 'tp @a %d %d %d %d %d' % HOME]
    lines += setup + ['@wait 3000']
    for _ in range(70):
        lines += summon()
    lines += ['@wait 4000', '@shot f000']
    rounds_log.append(['(initial scene)'])

    for r in range(1, rounds + 1):
        block = []
        if r % 10 == 5:  # night: block light shows, so a stale one does too
            block += ['time set 18000']
        if r % 10 == 0:
            block += ['time set 6000']
        if r == rounds // 2:  # leave the dimension and come back: every record and parked buffer is dropped
            block += ['execute in minecraft:the_nether run tp @a 0 90 0', '@wait 4000',
                      'execute in minecraft:overworld run tp @a %d %d %d %d %d' % HOME, '@wait 6000']
        if r % 13 == 0:  # the switch turned off and on again while displays are kept
            block += ['@static false', '@wait 700', '@static true']
        for _ in range(rnd.randint(1, 8)):
            block += operation()
            if rnd.random() < 0.3:  # the next change lands in another tick, maybe mid-interpolation
                block += ['@wait %d' % rnd.choice([30, 60, 120, 400])]
        if rnd.random() < 0.6:
            if rnd.random() < 0.5:
                block += ['@wait %d' % rnd.choice([60, 1500, 3000])]
            block += [camera()]
        # Long enough for interpolation and light to settle; the long ones let displays be parked first.
        block += ['@wait %d' % rnd.choice([2000, 2000, 4000]), '@shot f%03d' % r]
        lines += block
        rounds_log.append(block)
    # Items on the hotbar: the GUI draws them with the machinery the world is drawn with (26.2 crashed here).
    block = ['tp @a 0 -60 -8 0 -20', 'gamemode creative @a', 'clear @a', 'give @a minecraft:diamond_sword', '@wait 1500',
             'give @a minecraft:apple', '@wait 2500', '@shot f%03d' % (rounds + 1), 'clear @a', 'gamemode spectator @a']
    lines += block
    rounds_log.append(block)
    return lines, rounds_log


def glfw(ver):
    return ver.startswith(('1.21', '26.1', '26.2'))


def helper(ver, out):
    """Compiles Fuzz.java against this version's game into a mod jar."""
    cache = os.path.expanduser('~/.gradle/caches')
    old = ver.startswith('1.21')  # no merged jar there: the two halves, under Mojang names, as the dev client runs
    if old:
        cp = [sorted(glob.glob(os.path.join(cache, 'fabric-loom', 'minecraftMaven', 'net', 'minecraft', 'minecraft-' + half,
                                            ver + '-loom.mappings.*', '*.jar')))[-1] for half in ('clientonly', 'common')]
    else:
        cp = [os.path.join(cache, 'fabric-loom', ver, 'minecraft-merged.jar')]
    for name in ('fabric-loader', 'datafixerupper', 'joml', 'jspecify', 'brigadier', 'authlib', 'fastutil', 'guava'):
        found = [j for j in glob.glob(os.path.join(cache, 'modules-2', '**', name + '-*.jar'), recursive=True)
                 if not j.endswith('sources.jar')]
        cp.append(sorted(found)[-1])
    classes = os.path.join(out, 'classes')
    shutil.rmtree(classes, ignore_errors=True)
    source = open(os.path.join(HERE, 'Fuzz.java'), encoding='utf-8').read()
    if ver.startswith(('1.21', '26.1')):
        source = source.replace('mc.gameRenderer.mainRenderTarget()', 'mc.getMainRenderTarget()')
    os.makedirs(os.path.join(out, 'src'), exist_ok=True)
    sources = [os.path.join(out, 'src', 'Fuzz.java')]
    open(sources[0], 'w', encoding='utf-8').write(source)
    meta = {'schemaVersion': 1, 'id': 'uerfuzz', 'version': '1', 'environment': 'client',
            'entrypoints': {'client': ['Fuzz']}}
    if glfw(ver):
        hook = open(os.path.join(HERE, 'NoFocus.java'), encoding='utf-8').read()
        if old:  # 1.21.x creates the window in the constructor
            hook = (hook.replace('"createGlfwWindow"', '"<init>"')
                    .replace('private static void', 'private void')
                    .replace('CallbackInfoReturnable<Long> cir', 'org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci'))
        sources.append(os.path.join(out, 'src', 'NoFocus.java'))
        open(sources[-1], 'w', encoding='utf-8').write(hook)
        cp += sorted(glob.glob(os.path.join(cache, 'modules-2', '**', 'sponge-mixin-*.jar'), recursive=True))[-1:]
        cp += sorted(j for j in glob.glob(os.path.join(cache, 'modules-2', '**', 'lwjgl*.jar'), recursive=True)
                     if 'natives' not in j and 'sources' not in j)
        meta['mixins'] = ['uerfuzz.mixins.json']
    subprocess.run(['javac', '--release', '21' if old else '25', '-encoding', 'utf-8', '-proc:none', '-cp', os.pathsep.join(cp),
                    '-d', classes] + sources, check=True)
    jar = os.path.join(out, 'fuzz.jar')
    with zipfile.ZipFile(jar, 'w') as z:
        for c in glob.glob(os.path.join(classes, '**', '*.class'), recursive=True):
            z.write(c, os.path.relpath(c, classes).replace(os.sep, '/'))
        z.writestr('fabric.mod.json', json.dumps(meta))
        if glfw(ver):  # its package is the jar root: a mixin that cannot apply stops the game before the window
            z.writestr('uerfuzz.mixins.json', json.dumps({'required': True, 'package': 'uerfuzzmx', 'client': ['NoFocus'],
                                                          'injectors': {'defaultRequire': 1}}))
    return jar


def play(ver, mode, script, jar, out):
    run = os.path.join(ROOT, 'versions', ver, 'run')
    token = 'uerh' + uuid.uuid4().hex[:8]
    world = os.path.join(run, 'saves', 'uerfuzz')
    shutil.rmtree(world, ignore_errors=True)
    shutil.copytree(os.path.join(run, 'saves', 'uertest'), world, ignore=shutil.ignore_patterns('session.lock'))
    shots = os.path.join(run, 'screenshots')
    for g in glob.glob(os.path.join(shots, 'f*.png')):
        if os.path.basename(g)[1:4].isdigit():
            os.remove(g)
    mod = os.path.join(run, 'mods', 'zz-uerfuzz.jar')
    os.makedirs(os.path.dirname(mod), exist_ok=True)
    opts, cfg = os.path.join(run, 'options.txt'), os.path.join(run, 'config', 'kfc-ultimate-entity-renderer.json')
    keep = {p: open(p, 'rb').read() if os.path.exists(p) else None for p in (opts, cfg)}
    want = {'pauseOnLostFocus': 'false', 'fullscreen': 'false', 'soundCategory_master': '0.0',
            'onboardAccessibility': 'false', 'enableVsync': 'false', 'maxFps': '120', 'renderDistance': '8',
            'renderClouds': '"false"', 'gamma': '1.0', 'chatVisibility': '2', 'particles': '2', 'inactivityFpsLimit': '"minimized"'}
    lines = [l for l in (keep[opts] or b'').decode('utf-8').splitlines() if l.split(':')[0] not in want]
    log = os.path.join(out, mode + '.log')
    hide = None
    try:
        shutil.copy(jar, mod)
        open(opts, 'w', encoding='utf-8').write('\n'.join(lines + ['%s:%s' % kv for kv in want.items()]) + '\n')
        os.makedirs(os.path.dirname(cfg), exist_ok=True)
        json.dump({'enabled': mode == 'uer'}, open(cfg, 'w'))
        hide = subprocess.Popen(['powershell', '-NoProfile', '-ExecutionPolicy', 'Bypass', '-File',
                                 os.path.join(HERE, 'hide.ps1'), token], stdout=subprocess.PIPE, text=True)
        env = dict(os.environ, SDL_WINDOW_ACTIVATE_WHEN_SHOWN='0', SDL_WINDOW_ACTIVATE_WHEN_RAISED='0',
                   JAVA_TOOL_OPTIONS='-Djava.awt.headless=true -Dfile.encoding=UTF-8', UER_SCRIPT=script)
        with open(log, 'w', encoding='utf-8') as f:
            game = subprocess.Popen(
                ['cmd', '/c', os.path.join(ROOT, 'gradlew.bat'), ':%s:runClient' % ver, '--console=plain',
                 '--args=--quickPlaySingleplayer uerfuzz --username Tester --width 1280 --height 720 --' + token],
                cwd=ROOT, stdout=f, stderr=subprocess.STDOUT, env=env)
            try:
                game.wait(timeout=1500)
            except subprocess.TimeoutExpired:
                subprocess.run(['powershell', '-NoProfile', '-Command',
                                "Get-CimInstance Win32_Process | ?{$_.CommandLine -like '*%s*'} | "
                                "%%{Stop-Process -Id $_.ProcessId -Force}" % token])
                sys.exit('timeout, see ' + log)
    finally:
        if hide:
            took_focus = hide.poll() is not None
            hide.kill()
            if took_focus:
                sys.exit('the client took the foreground and was stopped: ' + hide.communicate()[0])
        if os.path.exists(mod):
            os.remove(mod)
        for p, data in keep.items():
            if data is not None:
                open(p, 'wb').write(data)
            elif os.path.exists(p):
                os.remove(p)
        shutil.rmtree(world, ignore_errors=True)
    text = open(log, encoding='utf-8', errors='replace').read()
    if glfw(ver) and 'UERFUZZ window created without focus' not in text:
        sys.exit('the no-focus hook did not run, see ' + log)
    if 'FUZZDONE' not in text:
        sys.exit('the script did not finish, see ' + log)
    for g in glob.glob(os.path.join(shots, 'f*.png')):
        if os.path.basename(g)[1:4].isdigit():
            shutil.move(g, os.path.join(out, mode + '-' + os.path.basename(g)))
    bad = [l for l in text.splitlines() if '<--[HERE]' in l]
    if bad:
        print('%d commands did not parse (the test is weaker than it looks), first: %s' % (len(bad), bad[0][-300:]))


def compare(out, rounds_log):
    failed = []
    for r, block in enumerate(rounds_log):
        name = 'f%03d.png' % r
        a, b = [Image.open(os.path.join(out, m + '-' + name)).convert('RGB') for m in ('uer', 'vanilla')]
        mask = ImageChops.difference(a, b).convert('L').point(lambda p: 255 if p > 16 else 0)
        pixels = mask.histogram()[255]
        if pixels <= 30:  # a few edge pixels of rotated faces
            continue
        failed.append((r, pixels, mask.getbbox()))
        marked = Image.composite(Image.new('RGB', a.size, (255, 0, 255)), a, mask)
        sheet = Image.new('RGB', (a.width * 3, a.height))
        for i, picture in enumerate((a, b, marked)):
            sheet.paste(picture, (a.width * i, 0))
        sheet.resize((a.width * 3 // 2, a.height // 2)).save(os.path.join(out, 'diff-f%03d.png' % r))
        open(os.path.join(out, 'diff-f%03d.txt' % r), 'w', encoding='utf-8').write('\n'.join(block) + '\n')
    for r, pixels, box in failed:
        print('round %d: %d px differ in %s' % (r, pixels, box))
    print('%d of %d rounds differ (%s)' % (len(failed), len(rounds_log), out))
    return not failed


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--ver', default='26.4.1', help='a 26.x node (the helper uses Mojang names)')
    ap.add_argument('--seed', type=int, default=1)
    ap.add_argument('--rounds', type=int, default=40)
    ap.add_argument('--compare-only', action='store_true')
    args = ap.parse_args()
    out = os.path.join(ROOT, 'build', 'fuzz', '%s-%d' % (args.ver, args.seed))
    os.makedirs(out, exist_ok=True)
    script, rounds_log = generate(args.seed, args.rounds, old_states=args.ver.split('.')[1] < '3')
    path = os.path.join(out, 'script.txt')
    open(path, 'w', encoding='utf-8').write('\n'.join(script) + '\n@wait 100\n')
    if not args.compare_only:
        jar = helper(args.ver, out)
        for mode in ('uer', 'vanilla'):
            play(args.ver, mode, path, jar, out)
    sys.exit(0 if compare(out, rounds_log) else 1)


if __name__ == '__main__':
    main()
