"""检查本次本地发布的坐标、变体文件及 SDK 间的依赖。兼容 Python 3.9。"""
import hashlib
import json
from pathlib import Path
import re
import sys
from xml.etree import ElementTree
from zipfile import ZipFile


def check_sources(repo, version, roots):
    # KMP 会把共享源集分发到不同目标，按包内路径和内容核对。
    published = set()
    for jar in repo.glob(f'com/github/**/{version}/*-sources.jar'):
        with ZipFile(jar) as archive:
            for name in archive.namelist():
                if name.endswith('.kt'):
                    prefix, _, path = name.partition('/')
                    key = path if prefix.endswith('Main') else name
                    published.add((key, hashlib.sha256(archive.read(name)).digest()))

    count = 0
    for root in roots:
        for source in root.glob('*/src/*/**/*.kt'):
            module, _, target, folder, *parts = source.relative_to(root).parts
            if module == 'app' or folder not in ('kotlin', 'java'):
                continue
            if target != 'main' and not target.endswith('Main'):
                continue
            if ('/'.join(parts), hashlib.sha256(source.read_bytes()).digest()) not in published:
                raise ValueError(f'源码附件缺少文件或内容不一致 {source}')
            count += 1
    if not count:
        raise ValueError('指定目录未找到 SDK 生产源码')
    print(f'已核对 {count} 个 Kotlin 源文件与本版源码附件')


def check(repo, roots=()):
    catalog = Path(__file__).with_name('gradle').joinpath('jdcr.versions.toml').read_text()
    version = re.search(r'^sdk = "([^"]+)"', catalog, re.M).group(1)
    if 'SNAPSHOT' in version or '+' in version:
        raise ValueError('SDK 版本必须固定')
    modules = re.findall(r'module = "([^"]+)"', catalog)
    if not modules:
        raise ValueError('未发现模块')

    def require_module(name, expected):
        group, artifact = name.split(':')
        if name == 'com.github.ljwx:JdcrPermissions' or expected != version:
            raise ValueError(f'发现旧坐标 {name} {expected}')
        path = repo / group.replace('.', '/') / artifact / version / f'{artifact}-{version}.pom'
        if not path.is_file():
            raise FileNotFoundError(path)

    for name in modules:
        require_module(name, version)
    count = 0
    for pom in repo.glob(f'com/github/**/{version}/*.pom'):
        project = ElementTree.parse(pom)
        for dep in project.findall('.//{*}dependency'):
            group = dep.findtext('{*}groupId')
            if group.startswith(('com.github.jdcr', 'com.github.ljwx')):
                require_module(group + ':' + dep.findtext('{*}artifactId'), dep.findtext('{*}version'))
        metadata = pom.with_suffix('.module')
        if not metadata.exists():
            name = project.findtext('{*}groupId') + ':' + project.findtext('{*}artifactId')
            if project.findtext('{*}packaging') == 'pom' and name not in modules:
                continue  # 兼容未列入当前目录的聚合 POM。
            raise FileNotFoundError(metadata)
        if pom.with_suffix('.aar').is_file():
            sources = pom.with_name(pom.stem + '-sources.jar')
            if not sources.is_file():
                raise FileNotFoundError(sources)
        count += 1
        for variant in json.loads(metadata.read_text())['variants']:
            for dep in variant.get('dependencies', []):
                if dep['group'].startswith(('com.github.jdcr', 'com.github.ljwx')):
                    require_module(dep['group'] + ':' + dep['module'], dep['version']['requires'])
            files = variant.get('files', [])
            if 'available-at' in variant:
                files = files + [variant['available-at']]
            for item in files:
                target = (metadata.parent / item['url']).resolve()
                if not target.is_file():
                    raise FileNotFoundError(target)
                if 'sha256' in item and hashlib.sha256(target.read_bytes()).hexdigest() != item['sha256']:
                    raise ValueError(f'校验失败 {target}')
    if count < len(modules):
        raise ValueError('缺少 Gradle Module Metadata')
    if roots:
        check_sources(repo, version, roots)
    print(f'{version}，目录含 {len(modules)} 个模块，已核对 {count} 份模块元数据')


if __name__ == '__main__':
    check(Path(sys.argv[1]), [Path(arg) for arg in sys.argv[2:]])
