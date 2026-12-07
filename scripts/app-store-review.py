#!/usr/bin/env python3
"""Puts a release's build up for App Review: see --help."""
import argparse
import os
import re
import sys
import time

from asc_api import Api, add_for_review, log, review_draft

USAGE = """\
    scripts/app-store-review.py --apple-id ID VERSION BUILD [--no-submit]

Waits until App Store Connect has processed build BUILD of VERSION, then
opens the App Store version named VERSION without a zero patch, 10.0.0 as 10.0
(or reuses it, or renames the one still being prepared),
attaches the build, fills each localization's What's New from marketing/whats-new.md,
adds the version to the app's iOS review draft, beside anything already waiting there (new asset packs),
and submits the draft; --no-submit leaves the submitting to the owner.
Reads ASC_KEY_ID, ASC_ISSUER_ID and ASC_KEY_PATH (the .p8) from the environment.
"""

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WHATS_NEW = os.path.join(ROOT, 'marketing', 'whats-new.md')
# why: processing usually takes 10–30 minutes; past this the run fails rather than holding a runner.
PROCESSING_LIMIT = 90 * 60


def whats_new():
    """Locale → the text under its `## <locale>` heading."""
    text = open(WHATS_NEW, encoding='utf-8').read()
    parts = re.split(r'^## (\S+)\s*$', text, flags=re.M)
    return {locale: body.strip() for locale, body in zip(parts[1::2], parts[2::2]) if body.strip()}


def processed_build(apple_id, version, build):
    """The build's id once App Store Connect has processed it."""
    deadline = time.time() + PROCESSING_LIMIT
    while True:
        # why: a fresh client each round, since a token lasts twenty minutes.
        found, _ = Api().all('/builds', **{'filter[app]': apple_id, 'filter[version]': build,
                                           'filter[preReleaseVersion.version]': version, 'limit': 1})
        state = found[0]['attributes']['processingState'] if found else 'NOT_YET_LISTED'
        if state == 'VALID':
            return found[0]['id']
        if state in ('FAILED', 'INVALID'):
            sys.exit('build %s of %s is %s in App Store Connect' % (build, version, state))
        if time.time() > deadline:
            sys.exit('build %s of %s still %s after %d minutes' % (build, version, state, PROCESSING_LIMIT // 60))
        log('build %s of %s: %s' % (build, version, state))
        time.sleep(60)


def app_store_version(api, apple_id, version):
    """The id of the App Store version VERSION, opened where none is."""
    found, _ = api.all('/apps/%s/appStoreVersions' % apple_id,
                       **{'filter[platform]': 'IOS', 'filter[versionString]': version, 'limit': 1})
    if found:
        return found[0]['id']
    # why: App Store Connect keeps one version in preparation; an earlier one left there takes this number.
    preparing, _ = api.all('/apps/%s/appStoreVersions' % apple_id,
                           **{'filter[platform]': 'IOS', 'filter[appStoreState]': 'PREPARE_FOR_SUBMISSION', 'limit': 1})
    if preparing:
        api.call('PATCH', '/appStoreVersions/%s' % preparing[0]['id'], {'data': {
            'type': 'appStoreVersions', 'id': preparing[0]['id'], 'attributes': {'versionString': version}}})
        return preparing[0]['id']
    return api.call('POST', '/appStoreVersions', {'data': {
        'type': 'appStoreVersions', 'attributes': {'platform': 'IOS', 'versionString': version},
        'relationships': {'app': {'data': {'type': 'apps', 'id': apple_id}}}}})['data']['id']


def main():
    parser = argparse.ArgumentParser(description=USAGE, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--apple-id', required=True)
    parser.add_argument('--no-submit', action='store_true')
    parser.add_argument('version')
    parser.add_argument('build')
    args = parser.parse_args()
    texts = whats_new()
    if not texts:
        parser.error('marketing/whats-new.md has no `## <locale>` section (see --help)')

    build = processed_build(args.apple_id, args.version, args.build)
    api = Api()
    name = re.sub(r'\.0$', '', args.version)
    version = app_store_version(api, args.apple_id, name)
    api.call('PATCH', '/appStoreVersions/%s/relationships/build' % version,
             {'data': {'type': 'builds', 'id': build}})
    print('App Store version %s carries build %s of %s' % (name, args.build, args.version))

    localizations, _ = api.all('/appStoreVersions/%s/appStoreVersionLocalizations' % version, limit=50)
    for localization in localizations:
        locale = localization['attributes']['locale']
        if locale not in texts:
            print("::warning::no What's New for %s in marketing/whats-new.md" % locale)
            continue
        api.call('PATCH', '/appStoreVersionLocalizations/%s' % localization['id'], {'data': {
            'type': 'appStoreVersionLocalizations', 'id': localization['id'],
            'attributes': {'whatsNew': texts[locale]}}})
        print("What's New set for %s" % locale)

    submission = review_draft(api, args.apple_id)
    add_for_review(api, submission, 'appStoreVersion', version)
    if args.no_submit:
        print('review draft %s is ready; submit it in App Store Connect' % submission)
        return
    api.call('PATCH', '/reviewSubmissions/%s' % submission, {'data': {
        'type': 'reviewSubmissions', 'id': submission, 'attributes': {'submitted': True}}})
    print('submitted for App Review: %s and whatever else the draft held' % name)


if __name__ == '__main__':
    main()
