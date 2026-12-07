#!/usr/bin/env python3
"""The recordings as Apple-hosted asset packs, one per language: see --help."""
import argparse
import hashlib
import json
import os
import subprocess
import sys
import tempfile

from asc_api import Api

USAGE = """\
The App Store build carries no recordings; each language's `catalog/audio/<lang>/`
travels as its own Background Assets pack, `audio-<lang>`, downloaded on demand (`RecordingPacks.swift`).
A pack keeps the catalog-relative paths, so `audio/de/words/hund.mp3` resolves unchanged.

    scripts/audio-packs.py build [lang...] [--out DIR]   # one .aar per language (default: all, into build/audio-packs)
    scripts/audio-packs.py pending                       # languages whose manifest has no upload tag on origin
    scripts/audio-packs.py upload --apple-id ID          # build, upload, tag and draft for review every pending language
    scripts/audio-packs.py draft --apple-id ID LANG...   # put each language's newest version in the review draft

A pack's content is its manifest: every recording's sha256 is in it.
An uploaded manifest is marked by the tag `audio-pack/<lang>/<first 12 hex of its sha256>`,
so a release uploads exactly the packs whose recordings changed.
`upload` and `draft` read ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_PATH (the .p8) from the environment.
A new version needs App Review before the App Store serves it: it lands in the app's iOS review draft,
which the owner submits, together with the app version a release brings (docs/distribution.md § Recording packs).
"""

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOG = os.path.join(ROOT, 'catalog')
AUDIO = os.path.join(CATALOG, 'audio')


def languages():
    return sorted(lang for lang in os.listdir(AUDIO)
                  if os.path.isfile(os.path.join(AUDIO, lang, 'manifest.json')))


def tag(lang):
    with open(os.path.join(AUDIO, lang, 'manifest.json'), 'rb') as f:
        return 'audio-pack/%s/%s' % (lang, hashlib.sha256(f.read()).hexdigest()[:12])


def build(lang, out):
    """Packages `catalog/audio/<lang>/` into OUT/audio-<lang>.aar; returns its path."""
    manifest = {
        'assetPackID': 'audio-%s' % lang,
        'downloadPolicy': {'onDemand': {}},
        'fileSelectors': [{'directory': 'audio/%s' % lang}],
        'platforms': ['iOS'],
    }
    os.makedirs(out, exist_ok=True)
    archive = os.path.join(out, 'audio-%s.aar' % lang)
    with tempfile.NamedTemporaryFile('w', suffix='.json', delete=False) as f:
        json.dump(manifest, f)
    try:
        # why: ba-package resolves the selectors against its working directory, which makes
        # the in-pack paths catalog-relative.
        subprocess.run(['xcrun', 'ba-package', 'package', f.name, '--output-path', archive, '--quiet'],
                       cwd=CATALOG, check=True)
    finally:
        os.unlink(f.name)
    return archive


def pending():
    remote = subprocess.run(['git', 'ls-remote', '--tags', 'origin', 'audio-pack/*'],
                            cwd=ROOT, check=True, capture_output=True, text=True).stdout
    uploaded = {line.split('refs/tags/', 1)[1] for line in remote.splitlines() if 'refs/tags/' in line}
    return [lang for lang in languages() if tag(lang) not in uploaded]


def upload(apple_id, out):
    env = {key: os.environ.get(key) for key in ('ASC_KEY_ID', 'ASC_ISSUER_ID', 'ASC_KEY_PATH')}
    missing = [key for key, value in env.items() if not value]
    if missing:
        sys.exit('unset: %s (see --help)' % ', '.join(missing))
    langs = pending()
    if not langs:
        print('every recording pack is uploaded')
    for lang in langs:
        archive = build(lang, out)
        print('uploading %s (%.1f MB)' % (os.path.basename(archive), os.path.getsize(archive) / 1e6), flush=True)
        subprocess.run(['xcrun', 'altool', '--upload-asset-pack', archive, '--apple-id', apple_id,
                        '--api-key', env['ASC_KEY_ID'], '--api-issuer', env['ASC_ISSUER_ID'],
                        '--p8-file-path', env['ASC_KEY_PATH'], '--wait'], check=True)
        name = tag(lang)
        subprocess.run(['git', 'tag', name], cwd=ROOT, check=True)
        subprocess.run(['git', 'push', '--quiet', 'origin', 'refs/tags/' + name], cwd=ROOT, check=True)
    if langs:
        # why: the packs are uploaded and tagged by now, so a draft that fails costs the owner
        # a few clicks in App Store Connect rather than the release.
        try:
            draft(apple_id, langs)
        except SystemExit as error:
            print('::warning::the review draft is not complete — add the packs by hand: %s' % error, flush=True)


def draft(apple_id, langs):
    """Puts each language's newest processed pack version into the app's iOS review draft,
    opening one where none is."""
    api = Api()
    packs, _ = api.all('/apps/%s/backgroundAssets' % apple_id, limit=200)
    pack_ids = {p['attributes']['assetPackIdentifier']: p['id'] for p in packs}
    drafts, _ = api.all('/reviewSubmissions', **{'filter[app]': apple_id, 'filter[platform]': 'IOS',
                                                 'filter[state]': 'READY_FOR_REVIEW', 'limit': 5})
    if drafts:
        submission = drafts[0]['id']
    else:
        submission = api.call('POST', '/reviewSubmissions', {'data': {
            'type': 'reviewSubmissions', 'attributes': {'platform': 'IOS'},
            'relationships': {'app': {'data': {'type': 'apps', 'id': apple_id}}}}})['data']['id']
    for lang in langs:
        versions, _ = api.all('/backgroundAssets/%s/versions' % pack_ids['audio-' + lang], limit=200)
        newest = max((v for v in versions if v['attributes']['state'] == 'COMPLETE'),
                     key=lambda v: int(v['attributes']['version']))
        api.call('POST', '/reviewSubmissionItems', {'data': {'type': 'reviewSubmissionItems', 'relationships': {
            'reviewSubmission': {'data': {'type': 'reviewSubmissions', 'id': submission}},
            'backgroundAssetVersion': {'data': {'type': 'backgroundAssetVersions', 'id': newest['id']}}}}})
        print('audio-%s version %s is in the review draft' % (lang, newest['attributes']['version']), flush=True)


def main():
    parser = argparse.ArgumentParser(description=USAGE, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest='command', required=True)
    b = sub.add_parser('build')
    b.add_argument('langs', nargs='*')
    b.add_argument('--out', default=os.path.join(ROOT, 'build', 'audio-packs'))
    sub.add_parser('pending')
    u = sub.add_parser('upload')
    u.add_argument('--apple-id', required=True)
    u.add_argument('--out', default=os.path.join(ROOT, 'build', 'audio-packs'))
    d = sub.add_parser('draft')
    d.add_argument('--apple-id', required=True)
    d.add_argument('langs', nargs='+')
    args = parser.parse_args()

    if args.command == 'build':
        unknown = set(args.langs) - set(languages())
        if unknown:
            parser.error('no recordings for %s (see --help)' % ', '.join(sorted(unknown)))
        for lang in args.langs or languages():
            print(build(lang, args.out))
    elif args.command == 'pending':
        print('\n'.join(pending()))
    elif args.command == 'draft':
        unknown = set(args.langs) - set(languages())
        if unknown:
            parser.error('no recordings for %s (see --help)' % ', '.join(sorted(unknown)))
        draft(args.apple_id, args.langs)
    else:
        upload(args.apple_id, args.out)


if __name__ == '__main__':
    main()
