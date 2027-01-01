#!/usr/bin/env python3
"""Derive category IDs, class slots and weights from the exact Renewed game revision."""
from pathlib import Path
import re
import sys
root=Path(__file__).resolve().parents[2]
game=root/'core/src/main/java/com/shatteredpixel/shatteredpixeldungeon'
s=(game/'items/Generator.java').read_text()
enum=s.split('public enum Category {',1)[1].split('public Class<?>[] classes;',1)[0]
categories=re.findall(r'^\s*(\w+)\s*\(\s*(\d+)\s*,\s*(\d+)\s*,\s*[\w.]+\.class\s*\)',enum,re.M)
assert len(categories)==23, categories
out=['// Generated from Generator.java by tools/generate-catalog.py; do not edit.',
     '#![allow(dead_code)]',
     '#[derive(Clone, Copy)]',
     'pub struct Table { pub names: &\'static [&\'static str], pub primary: &\'static [f32], pub secondary: Option<&\'static [f32]> }',
     f'pub const N: usize = {len(categories)};']
for i,(name,*_) in enumerate(categories): out.append(f'pub const {name}: usize = {i};')
out.append('pub const CATEGORY_NAMES: [&str; N] = ['+', '.join('"'+n+'"' for n,*_ in categories)+'];')
out.append('pub const GENERAL_FIRST: [u8; N] = ['+', '.join(a for _,a,b in categories)+'];')
out.append('pub const GENERAL_SECOND: [u8; N] = ['+', '.join(b for _,a,b in categories)+'];')
def arr(name,tag):
    m=re.search(r'\b'+name+r'\.'+tag+r'\s*=\s*new float\[\]\s*\{([^}]+)\}',s)
    if not m: return []
    return [v.strip() for v in m.group(1).split(',') if v.strip()]
def floatlist(a): return '['+', '.join(v if '.' in v else v+'.0' for v in a)+']'
out.append('pub const TABLES: [Table; N] = [')
for name,_,_ in categories:
    m=re.search(r'\b'+name+r'\.classes\s*=\s*new Class<\?>\[\]\s*\{([^}]*)\}',s)
    assert m, name
    classes=re.findall(r'([\w.]+)\.class',re.sub(r'//[^\n]*','',m.group(1)))
    a,b=arr(name,'defaultProbs'),arr(name,'defaultProbs2')
    assert not a or len(a)==len(classes),(name,a,classes)
    assert not b or len(b)==len(classes),(name,b,classes)
    names='['+', '.join('"'+name.replace('.','$')+'"' for name in classes)+']'
    out.append(f'    Table {{ names: &{names}, primary: &{floatlist(a)}, secondary: '+('Some(&'+floatlist(b)+')' if b else 'None')+' },')
out.append('];')
for path,tag,prefix in [('items/weapon/Weapon.java','Enchantment','WEAPON'),('items/armor/Armor.java','Glyph','ARMOR')]:
    data=(game/path).read_text().split('public static abstract class '+tag,1)[1]
    for kind in ('common','uncommon','rare','curses'):
        m=re.search(r'Class<\?>\[\]\s*'+kind+r'\s*=\s*new Class<\?>\[\]\s*\{([^}]*)\}',data)
        assert m,(path,kind)
        names=re.findall(r'(\w+)\.class',m.group(1))
        out.append('pub const '+prefix+'_'+kind.upper()+': &[&str] = &['+', '.join('"'+n+'"' for n in names)+'];')
out.append('')
content='\n'.join(out)
if '--check' in sys.argv:
    assert (root/'seed-search/src/catalog.rs').read_text()==content,"catalog drift: regenerate"
else:
    (root/'seed-search/src/catalog.rs').write_text(content)
