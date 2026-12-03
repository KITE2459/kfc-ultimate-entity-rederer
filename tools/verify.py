"""Static checks for the mod source. No compiler here, so these stand in for one."""
import os,re,sys,zipfile,glob

# On the compile classpath but not inside loom-cache, so imports from these are taken on trust.
TRUSTED=('java.','javax.','org.lwjgl.','org.joml.','com.google.gson.','org.slf4j.',
         'org.spongepowered.','com.llamalad7.mixinextras.','org.jspecify.','net.fabricmc.','it.unimi.dsi.','com.mojang.','com.terraformersmc.','net.caffeinemc.',
         'net.irisshaders.','org.objectweb.asm.','kite.ultimateentityrenderer.')
JAVA_LANG={'String','Integer','Long','Float','Double','Boolean','Byte','Short','Character','Math',
 'Object','System','Thread','Class','Exception','RuntimeException','Throwable','StringBuilder',
 'Number','Void','Record','Enum','Iterable','Comparable','Runnable','Override','Deprecated',
 'SuppressWarnings','FunctionalInterface','SafeVarargs'}

bad=0
def fail(*a):
    global bad; bad+=1; print(*a)

entries=set()
for j in glob.glob('.gradle/loom-cache/**/*.jar',recursive=True):
    if 'sources' in j or j.endswith('.backup'): continue
    try:
        with zipfile.ZipFile(j) as z:
            entries.update(n[:-6].replace('/','.') for n in z.namelist() if n.endswith('.class'))
    except Exception: pass

def strip(src):
    """Drop comments and string literals; a sentence in a doc comment is not a reference."""
    src=re.sub(r'/\*.*?\*/','',src,flags=re.S)
    src=re.sub(r'//[^\n]*','',src)
    return re.sub(r'"(?:\\.|[^"\\])*"','""',src)

def record_components(body):
    """Record components are declared in the header and get an accessor with the same name, so a
    call like info.blendFactors() has no `blendFactors(` anywhere to find."""
    m = re.search(r'\brecord\s+\w+\s*\((.*?)\)\s*\{', body, re.S)
    return set(re.findall(r'([\w$]+)\s*(?:,|$)', m.group(1))) if m else set()


def declares(body, member, as_call):
    """Is `member` declared in `body`?

    Split by kind, because accessors here mirror their backing field: searching for the bare name
    finds the field and reports a deleted method as present, which is exactly how a renamed
    accessor slipped through once.
    """
    if member in record_components(body):
        return True
    # Lookbehind excludes `something.member`, so the class's own calls to a member do not count as
    # declaring it. Without that, a renamed record component looked present because the same file
    # still called it through a variable.
    if as_call:
        return re.search(r'(?<![.\w])' + re.escape(member) + r'\s*\(', body) is not None
    return re.search(r'(?<![.\w])' + re.escape(member) + r'\s*[=;,)]', body) is not None


def check_uses(c, var, cls, body, f, fail):
    for u in re.finditer(r'(?<![.\w])' + re.escape(var) + r'\.([\w$]+)(\s*\()?', c):
        # An uppercase member is a nested type (DroConfig.Fallback), not something to look up.
        if u.group(1)[0].isupper():
            continue
        if not declares(body, u.group(1), u.group(2) is not None):
            fail('NO SUCH MEMBER', f, '->', cls + '.' + u.group(1))


srcs={}; code={}; usage={}; pkg_of={}
INACTIVE=re.compile(r'(//\?[^\n]*\n)[ \t]*/\*((?:(?!\*/).)*)\*/(?=//\?)', re.S)
for root,_,names in os.walk('src'):
    for f in sorted(names):
        if not f.endswith('.java'): continue
        # Code Stonecutter has commented out for this version (`/* ... *///?`) is not checked: it belongs to
        # other versions, and reading it buried every real finding under hundreds of false ones.
        raw=open(os.path.join(root,f),encoding='utf-8').read()
        srcs[f]=INACTIVE.sub(r'\1',raw)
        # ...but a name used only by another version's code is still used: the unused checks read that too.
        usage[f]=strip(INACTIVE.sub(r'\1\2',raw))
        # Fully qualified uses are rewritten to the simple name so one set of rules covers both.
        # DroStats reaches the manager through a fully qualified call, and that was invisible before.
        code[f]=re.sub(r'kite\.ultimateentityrenderer\.[\w.]*?\.([A-Z]\w*)', r'\1', strip(srcs[f]))
        pkg_of[f]=root
by_pkg={}
for f,d in pkg_of.items(): by_pkg.setdefault(d,set()).add(f[:-5])

for f,s in srcs.items():
    if s.count('{')!=s.count('}'): fail('BRACE',f)
    if s.count('(')!=s.count(')'): fail('PAREN',f)

    imported={}
    # A stripped fully qualified name counts as imported: it named the class just as explicitly.
    for n in set(re.findall(r'(?<![.\w])([A-Z]\w*)\.', code[f])):
        if n+'.java' in srcs: imported.setdefault(n, 'kite.ultimateentityrenderer.'+n)
    for m in re.finditer(r'^import\s+(static\s+)?([\w.]+);',s,re.M):
        fq=m.group(2); simple=fq.split('.')[-1]; imported[simple]=fq
        if not fq.startswith(TRUSTED) and fq not in entries: fail('MISSING IMPORT',f,fq)
        # Removing the last use of a type leaves its import behind; javac only warns, so it is
        # invisible until someone reads the file.
        # The import line itself does not count: the name there is preceded by a dot, which the
        # lookbehind rejects. So zero matches means genuinely unused.
        if m.group(1) is None and simple != '*':
            uses = len(re.findall(r'(?<![.\w])' + re.escape(simple) + r'(?![\w])', usage[f]))
            if uses == 0: fail('UNUSED IMPORT',f,fq)

    for m in re.finditer(r'private (?:static )?(?:final )?[\w<>\[\], .]+? ([\w$]+)\s*[=;]',code[f]):
        n=m.group(1)
        if len(re.findall(re.escape(n)+r'\b',usage[f]))<2: fail('UNUSED FIELD',f,n)

    # Private methods too. blurOf/mipmapOf survived a refactor because only fields were checked.
    # Mixin handlers are excluded: the framework calls them from the annotation, never by name.
    INJECTED=re.compile(r'@(?:Inject|Redirect|Overwrite|ModifyArgs?|ModifyVariable|ModifyConstant'
                        r'|WrapOperation|WrapWithCondition|Accessor|Invoker)\b')
    for m in re.finditer(r'private (?:static )?[\w<>\[\], .]+?\s+([\w$]+)\s*\(',code[f]):
        n=m.group(1)
        head=code[f].rfind('}',0,m.start()), code[f].rfind(';',0,m.start())
        if INJECTED.search(code[f][max(head):m.start()]): continue
        uses=len(re.findall(re.escape(n)+r'\s*\(',usage[f]))+len(re.findall(r'::\s*'+re.escape(n),usage[f]))
        if uses<2: fail('UNUSED METHOD',f,n)

    # types declared inside this file (nested classes, enums, records, interfaces)
    c=code[f]
    local=set(re.findall(r'\b(?:class|interface|enum|record|@interface)\s+(\w+)',c))
    siblings=by_pkg[pkg_of[f]]

    # Every simple Name.<member> - field access included, which is what a method-only
    # check missed when InstancedMesh.diagnostics went in without its import.
    for m in re.finditer(r'(?<![.\w])([A-Z]\w*)\.(\w+)',c):
        cls,mem=m.group(1),m.group(2)
        if cls.isupper() or cls in JAVA_LANG or cls in local or cls in siblings: continue
        if cls in imported: continue
        fail('NOT IMPORTED',f,'->',cls+'.'+mem)

    # Any class of ours, not just same-package ones. The first version only checked siblings, so a
    # cross-package call like DroStats -> DisplayInstanceManager was never verified at all.
    for cls in set(re.findall(r'(?<![.\w])([A-Z]\w*)\.\w+',c)):
        # An explicit import shadows a same-package class of that name (our RenderPipeline stand-in).
        if cls in imported and not imported[cls].startswith('kite.ultimateentityrenderer.'): continue
        ours_here = cls in siblings or cls in imported
        if not ours_here or cls==f[:-5] or cls+'.java' not in code:
            continue
        check_uses(c, cls, cls, code[cls+'.java'], f, fail)

    # var locals initialised from one of our factories: resolve through the declared return type.
    var_types={}
    # Only a bare `var x = Foo.bar();`. A chained initialiser would need the return type of the
    # last call in the chain, and guessing from the first one names the wrong class entirely.
    for m in re.finditer(r'\bvar\s+(\w+)\s*=\s*([A-Z]\w*)\.(\w+)\s*\(\s*\)\s*;', c):
        var, owner, call = m.group(1), m.group(2), m.group(3)
        if owner+'.java' not in code: continue
        rt = re.search(r'(?:public|private|protected)\s+(?:static\s+)?([A-Z]\w*)\s+'+re.escape(call)+r'\s*\(',
                       code[owner+'.java'])
        if rt and rt.group(1)+'.java' in code: var_types[var]=rt.group(1)
    for var, cls in var_types.items():
        check_uses(c, var, cls, code[cls+'.java'], f, fail)

    # Locals and fields typed by one of our classes, then used as name.member. This is how the
    # manager is reached from DroStats, and how a removed accessor would slip through.
    for m in re.finditer(r'(?<![.\w])([A-Z]\w*)\s+(\w+)\s*=', c):
        cls, var = m.group(1), m.group(2)
        if cls+'.java' not in code or cls==f[:-5]:
            continue
        if cls in imported and not imported[cls].startswith('kite.ultimateentityrenderer.'):
            continue  # an import shadows the same-package stand-in of that name
        if not (cls in siblings or cls in imported):
            continue
        check_uses(c, var, cls, code[cls+'.java'], f, fail)

# ---- config sections: fields read through a local, and enum constants in switch cases.
# Neither is a "ClassName.member" reference, so both slipped past the check above: a renamed
# config field and a renamed enum constant were only found by reading the code by hand.
cfgsrc = code.get('DroConfig.java','')
sections = {}
for m in re.finditer(r'public static final class (\w+) \{(.*?)\n\t\}', cfgsrc, re.S):
    sections[m.group(1)] = set(re.findall(r'public [\w<>\[\], .]+? ([\w$]+)\s*[=;]', m.group(2)))
enums = {}
for m in re.finditer(r'public enum (\w+) \{(.*?)\n\t\}', cfgsrc, re.S):
    # Lookahead, not a consumed delimiter: the last constant has no trailing comma.
    # End of the captured body counts as a delimiter: the last constant has no trailing comma.
    enums[m.group(1)] = set(re.findall(r'([A-Z][A-Z_]+)\s*(?=[,;}]|\s*$)', m.group(2)))

for f, c in code.items():
    if f == 'DroConfig.java':
        continue
    # locals declared as DroConfig.<Section>, then read as name.field
    for m in re.finditer(r'DroConfig\.(\w+)\s+(\w+)\s*[=)]', c):
        sec, var = m.group(1), m.group(2)
        if sec not in sections:
            continue
        for u in re.finditer(r'(?<![.\w])' + re.escape(var) + r'\.([\w$]+)', c):
            if u.group(1) not in sections[sec]:
                fail('NO SUCH CONFIG FIELD', f, '->', sec + '.' + u.group(1))
    # switch over a config enum
    known = set().union(*enums.values()) if enums else set()
    for m in re.finditer(r'case ([A-Z][A-Z_]+)\s*->', c):
        if m.group(1) not in known:
            fail('NO SUCH ENUM CONSTANT', f, '->', m.group(1))

# ---- the design doc's (docs/DESIGN.md) config example must match the real fields, or it teaches settings that
# silently do nothing. Gson ignores unknown keys, so a stale example never fails at runtime.
import json
if os.path.isfile('docs/DESIGN.md'):
    doc = open('docs/DESIGN.md', encoding='utf-8').read()
    block = re.search(r'```json\n(\{.*?\n\})\n```', doc, re.S)
    if block:
        try:
            example = json.loads(block.group(1))
        except Exception as e:
            example = None
            fail('DESIGN CONFIG', 'example is not valid JSON:', e)
        if example is not None:
            top = set(re.findall(r'^\tpublic [\w.]+ (\w+)\s*=', cfgsrc, re.M))
            for k in example:
                if k not in top: fail('DESIGN CONFIG', 'no such top-level setting:', k)
            for k in top:
                if k not in example: fail('DESIGN CONFIG', 'setting missing from example:', k)
            for name, fields in sections.items():
                key = name[0].lower() + name[1:]
                if key in example and isinstance(example[key], dict):
                    for k in example[key]:
                        if k not in fields: fail('DESIGN CONFIG', f'no such {key} setting:', k)
                    for k in fields:
                        if k not in example[key]: fail('DESIGN CONFIG', f'{key} setting missing:', k)

print(f'files: {len(srcs)}   PROBLEMS: {bad}')
sys.exit(1 if bad else 0)
