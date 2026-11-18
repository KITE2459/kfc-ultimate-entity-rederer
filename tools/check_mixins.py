"""Checks every mixin target of a 26.x build against the real Minecraft classes.

On 26.x nothing is remapped, so a mixin's targets are plain strings the compiler never looks at: a
wrong name or descriptor only shows when the game starts. This reads the sources Stonecutter generated
for a version, and for each mixin looks up its @Inject methods and @Accessor/@Invoker members in the
target class with javap.

    python tools/check_mixins.py 26.2 [26.1 ...]

On 1.21.x the annotation processor also resolves targets for the refmap, but warns instead of failing.
"""
import glob
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


_classpaths = {}


def classpath(version):
    """The jars the node compiles against, as Gradle reports them (works for every version, mapped or not)."""
    if version not in _classpaths:
        gradle = os.path.join(ROOT, 'gradlew.bat' if os.name == 'nt' else 'gradlew')
        out = subprocess.run([gradle, f':{version}:printMinecraftClasspath', '-q'], cwd=ROOT, capture_output=True, text=True)
        line = next((l for l in out.stdout.splitlines() if l.startswith('MCCP=')), None)
        if line is None:
            sys.exit('could not get the classpath of ' + version + ':\n' + out.stdout + out.stderr)
        _classpaths[version] = line[5:]
    return _classpaths[version]


def javap(version, cls):
    out = subprocess.run(['javap', '-s', '-p', '-cp', classpath(version), cls], capture_output=True, text=True)
    if out.returncode != 0:
        return None
    members = set()
    name = None
    for line in out.stdout.splitlines():
        line = line.strip()
        m = re.search(r'([\w$<>]+)\(.*\)', line)
        if m and not line.startswith('descriptor'):
            name = m.group(1)
            continue
        f = re.search(r'([\w$]+);$', line)
        if f and not line.startswith('descriptor'):
            name = f.group(1)
            continue
        if line.startswith('descriptor:') and name:
            desc = line.split(':', 1)[1].strip()
            members.add(name + desc)
            members.add(name)
            name = None
    return members


def check(version):
    src = os.path.join(ROOT, 'versions', version, 'build', 'generated', 'stonecutter', 'client', 'java')
    if not os.path.isdir(src):
        src = os.path.join(ROOT, 'src', 'client', 'java')  # the active version is built straight from src
    mixin_json = os.path.join(ROOT, 'versions', version, 'build', 'resources', 'client', 'kfc-ultimate-entity-renderer.client.mixins.json')
    listed = set(re.findall(r'"(\w+)"', re.search(r'"client"\s*:\s*\[([^\]]*)\]', open(mixin_json, encoding='utf-8').read()).group(1)))
    problems = 0
    checked = 0
    for path in sorted(glob.glob(os.path.join(src, '**', 'mixin', '*.java'), recursive=True)):
        name = os.path.basename(path)[:-5]
        text = open(path, encoding='utf-8').read()
        # Drop what Stonecutter commented out for this version, then ordinary comments.
        text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
        text = re.sub(r'//[^\n]*', '', text)
        if '@Mixin' not in text:
            if name in listed:
                print(f'  {version} {name}: listed in the mixin config but empty on this version')
                problems += 1
            continue
        if name not in listed:
            print(f'  {version} {name}: has code on this version but is not in the mixin config')
            problems += 1
            continue

        if '@Pseudo' in text:
            continue  # targets another mod's classes, which are not on the classpath
        imports = dict((m.group(2), m.group(1) + '.' + m.group(2)) for m in re.finditer(r'import ([\w.]+)\.(\w+);', text))
        m = re.search(r'@Mixin\(\s*(?:targets\s*=\s*"([^"]+)"|([\w.]+)\.class)', text)
        if m.group(1):
            target = m.group(1)
        else:
            parts = m.group(2).split('.')
            base = imports.get(parts[0], parts[0])
            target = base + ''.join('$' + p for p in parts[1:])
        members = javap(version, target)
        if members is None:
            print(f'  {version} {name}: target class {target} does not exist')
            problems += 1
            continue

        wanted = []
        for inj in re.finditer(r'method\s*=\s*((?:"[^"]*"\s*\+?\s*)+)', text):
            wanted.append(''.join(re.findall(r'"([^"]*)"', inj.group(1))))
        for const in re.finditer(r'String\s+\w+\s*=\s*((?:"[^"]*"\s*\+?\s*)+);', text):
            value = ''.join(re.findall(r'"([^"]*)"', const.group(1)))
            # An @At target constant names a call site in the method, not a member of the mixin target.
            if not value.startswith('L'):
                wanted.append(value)
        for acc in re.finditer(r'@(?:Accessor|Invoker)\("([^"]+)"\)', text):
            wanted.append(acc.group(1))
        for w in wanted:
            checked += 1
            if w not in members:
                print(f'  {version} {name}: {target} has no member {w}')
                problems += 1
    print(f'{version}: {checked} targets checked, {problems} problems')
    return problems


if __name__ == '__main__':
    sys.exit(1 if sum(check(v) for v in sys.argv[1:]) else 0)
