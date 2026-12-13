#!/usr/bin/env python3
"""Offline adversarial regression tests for the real previous-release upgrade gate."""
from __future__ import annotations
import base64
import contextlib
import copy
import importlib.util
import io
import json
from pathlib import Path
import secrets
import shutil
import subprocess
import sys
import tempfile
from unittest.mock import call, patch

ROOT=Path(__file__).resolve().parents[1]


def load():
    spec=importlib.util.spec_from_file_location('issue57runtime',ROOT/'scripts/issue57-upgrade-path.py')
    assert spec and spec.loader
    mod=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def expect_failure(func,label):
    try:func()
    except (AssertionError,ValueError,Exception):
        print('PASS: blocked '+label)
    else:raise AssertionError('Unsafe upgrade behavior accepted: '+label)


def predecessor_cache_tests():
    mod = load()
    with tempfile.TemporaryDirectory() as folder:
        root = Path(folder)
        assert mod.predecessor_build_input(root, 'a' * 40) is None
        dockerfile = root / 'Dockerfile'
        original = 'FROM example\nCOPY docker/ ./\nRUN abuild -F -r\n'
        dockerfile.write_text(original)
        recipe = root / 'docker/libmspack/APKBUILD'
        recipe.parent.mkdir(parents=True)
        recipe.write_text(f'{mod.MSPACK_SHA256}  libmspack-0.12alpha.tar.gz\n')
        expect_failure(lambda: mod.predecessor_build_input(root, mod.V210_COMMIT), 'changed v2.1.0 Dockerfile')
        with patch.object(mod, 'V210_DOCKERFILE_SHA256', mod.sha(original.encode())):
            with patch.object(mod.subprocess, 'run', return_value=subprocess.CompletedProcess([], 0, '')) as run:
                mod.build_upgrade_image('prior', root, predecessor_commit=mod.V210_COMMIT)
            assert run.call_args.args[0][-3:] == ['--file', '-', str(root)]
            data = run.call_args.kwargs['input']
            added = [line for line in data.splitlines(keepends=True) if line.startswith('ADD ')]
            assert len(added) == 1 and data.replace(added[0], '') == original
            assert added[0].startswith(f'ADD --checksum=sha256:{mod.MSPACK_SHA256} https://deb.debian.org/')
            assert added[0].endswith(' /var/cache/distfiles/libmspack-0.12alpha.tar.gz\n')
            assert dockerfile.read_text() == original
            recipe.write_text('mismatched checksum\n')
            expect_failure(lambda: mod.predecessor_build_input(root, mod.V210_COMMIT), 'changed source digest')
    print('PASS: only the verified prior release gets the pinned source cache')


def build_retry_tests():
    mod=load()
    secret='synthetic-repository-password'
    transfer=('#12 31.72 [ERROR] Non-resolvable parent POM for example:app:1: '
              'Could not transfer artifact example:parent:pom:1 from/to central '
              f'(https://user:{secret}@repo.maven.apache.org/maven2): status code: 429, '
              'reason phrase: Too Many Requests (429)\n' + 'BuildKit summary\n'*80)
    def exercise(failures, success, delays):
        results=[subprocess.CompletedProcess([],1,log) for log in failures]
        if success:
            results.append(subprocess.CompletedProcess([],0,''))
        output=io.StringIO()
        with patch.object(mod.subprocess,'run',side_effect=results) as run, \
                patch.object(mod.time,'sleep') as sleep, patch.object(mod.secrets,'randbelow',return_value=0), \
                contextlib.redirect_stdout(output), contextlib.redirect_stderr(output):
            try:
                mod.build_upgrade_image('fixture:old',Path('fixture'))
            except RuntimeError as error:
                assert not success and secret not in str(error)
            else:
                assert success, 'Failed Docker build was accepted'
            assert secret not in output.getvalue()
            assert sleep.call_args_list==[call(delay) for delay in delays]
            assert run.call_count==len(results)
            for invocation in run.call_args_list:
                assert invocation.args[0]==['docker','build','--progress=plain','-t','fixture:old','fixture']
                assert invocation.kwargs['stderr']==subprocess.STDOUT

    exercise([],True,[])
    exercise([transfer,transfer.replace('429','503')],True,[60,60])
    exercise([transfer]*4,False,[60,120,240])
    exercise([transfer,'[ERROR] COMPILATION ERROR'],False,[60])
    for failure in (transfer.replace('429','404'),transfer.replace('[ERROR]','[WARNING]'),
                    'failed to fetch docker image: status code: 429',
                    '[ERROR] API test expected HTTP 200 but received HTTP 503',
                    transfer+'[ERROR] Compilation failure: cannot find symbol',
                    transfer+'[ERROR] There are test failures.',
                    transfer+'[ERROR] Tests run: 3, Failures: 0, Errors: 1'):
        exercise([failure],False,[])
    failure = f'>>> ERROR: libmspack: fetch failed\n{secret}\n' + 'BuildKit summary\n'*80
    with patch.object(mod.subprocess, 'run', return_value=subprocess.CompletedProcess([],1,failure)) as run:
        try:
            mod.build_upgrade_image('fixture:next', Path('fixture'), max_attempts=1)
        except RuntimeError as error:
            assert 'libmspack source download failed' in str(error) and secret not in str(error)
        else:
            raise AssertionError('Failed native package fetch was accepted')
        assert run.call_count == 1
    print('PASS: bounded Maven transfer retries, redacted errors and blocking compiler/test failures')


def structural_negative_tests():
    paths=['config/upgrade-baseline.json',
           'src/test/resources/upgrade-fixtures/v2.1beta1/seed.sql.template',
           'src/test/resources/upgrade-fixtures/v2.1beta1/h2-schema/V1__initial_schema.sql',
           'src/test/resources/upgrade-fixtures/v2.1beta1/h2-schema/V3__external_identities.sql',
           'src/test/resources/upgrade-fixtures/v2.1beta1/h2-schema/V4__authentication_settings.sql',
           'src/test/java/info/trizub/clamav/webclient/db/Issue57H2UpgradeFixtureTest.java',
           'scripts/issue57-upgrade-path.py','scripts/issue58-resolve-predecessor.py','scripts/ci-detect-changes.py',
           'scripts/ci-evaluate-gate.py',
           '.github/workflows/ci.yml','.github/workflows/release.yml']
    with tempfile.TemporaryDirectory(prefix='issue57-policy-') as folder:
        tmp=Path(folder)
        for name in paths:
            target=tmp/name;target.parent.mkdir(parents=True,exist_ok=True)
            shutil.copy2(ROOT/name,target)
        validator=ROOT/'scripts/check-issue57-upgrade-path.py'
        def run_policy(expected_success:bool,label:str):
            p=subprocess.run([sys.executable,str(validator),'--root',str(tmp)],
                             capture_output=True,text=True)
            assert (p.returncode==0)==expected_success, f'{label}: {p.stdout}\n{p.stderr}'
            print('PASS:',label)
        run_policy(True,'complete upgrade gate accepted')
        mutations=[
          ('.github/workflows/ci.yml', 'gate:\n    name: gate', 'gate:\n    name: gate',
           'original gate structure remains'),
          ('.github/workflows/release.yml',
           'db-migrations, upgrade-path, cli-test', 'db-migrations, cli-test',
           'removed release promotion dependency'),
          ('.github/workflows/release.yml',
           'matrix:\n        vendor: [h2, postgresql]', 'matrix:\n        vendor: [h2]',
           'removed PostgreSQL upgrade branch'),
          ('.github/workflows/ci.yml',
           'matrix:\n        vendor: [h2, postgresql]', 'matrix:\n        vendor: [postgresql]',
           'removed H2 upgrade branch'),
          ('src/test/resources/upgrade-fixtures/v2.1beta1/seed.sql.template',
           'INSERT INTO api_credentials', 'INSERT INTO removed_api_credentials',
           'removed token history fixture'),
          ('scripts/issue57-upgrade-path.py',
           'assert_preserved(before,after,key,secrets_map)', '# disabled integrity check',
           'disabled historical row comparison'),
          ('scripts/issue57-upgrade-path.py',
           'fixture_decrypt(key, provider, encrypted.group())', 'secret_map[provider]',
           'disabled AES-GCM proof'),
          ('scripts/issue57-upgrade-path.py',
           "if actual != cfg['commit_sha']:", "if False:",
           'tampered immutable predecessor provenance'),
          ('config/upgrade-baseline.json',
           '"fixture_source_commit": "d06ea6a8ea4d2fd6c89fea1c4be7f55707c77eb3"',
           '"fixture_source_commit": "unverified-floating-tag"',
           'unverified historical seed provenance'),
          ('scripts/issue58-resolve-predecessor.py',
           'version >= candidate_version',
           'False', 'newer and equal-version predecessor allowed'),
        ]
        for name,needle,replacement,label in mutations[1:]:
            file=tmp/name; original=file.read_text()
            assert needle in original, 'Missing mutation target: '+label
            file.write_text(original.replace(needle,replacement,1))
            run_policy(False,label)
            file.write_text(original)


def data_tests():
    mod=load()
    key=secrets.token_bytes(32)
    raw='clamv_'+base64.urlsafe_b64encode(secrets.token_bytes(32)).decode().rstrip('=')
    secrets_map={k:secrets.token_urlsafe(16) for k in ('ldap','oidc')}
    template=ROOT/'src/test/resources/upgrade-fixtures/v2.1beta1/seed.sql.template'
    sql=mod.render_fixture(template,key,raw,secrets_map)
    assert 'INSERT INTO app_users' in sql and 'INSERT INTO scan_jobs' in sql
    assert all(placeholder not in sql for placeholder in ('__TOKEN_HASH__','__TOKEN_PREFIX__','__LDAP_CIPHER__','__OIDC_CIPHER__'))
    assert mod.sha(raw.encode()) in sql and raw not in sql, 'Only API token hash may be stored'
    print('PASS: versioned fixture renders historical users, token hash, job and encrypted providers')
    for provider in ('ldap','oidc'):
        ciphertext=mod.fixture_cipher(key,provider,secrets_map[provider])
        assert mod.fixture_decrypt(key,provider,ciphertext)==secrets_map[provider]
        expect_failure(lambda provider=provider,ciphertext=ciphertext:mod.fixture_decrypt(secrets.token_bytes(32),provider,ciphertext),
                       provider+' changed encryption key')
    fixture={
        'user':['upgrade57-user:$2b$12$synthetic:TRUE'],
        'user-roles':['ROLE_OPERATOR','ROLE_VIEWER'],
        'token':['a'*64+':clamv_token:health:read,jobs:read,endpoints:read'],
        'endpoint':['upgrade57-endpoint:localhost:3310:TRUE'],
        'job':['upgrade57-job:UPLOAD:FINISHED:OK:upgrade57-file.txt:upgrade57-user'],
        'job-owner':['5702'],
        'audit':['SCAN_RESULT:historical audit'],
        'ldap':['{}:'+mod.fixture_cipher(key,'ldap',secrets_map['ldap'])+':fixture'],
        'oidc':['{}:'+mod.fixture_cipher(key,'oidc',secrets_map['oidc'])+':fixture'],
    }
    encoded='\n'.join(k+'='+base64.urlsafe_b64encode(v.encode()).decode().rstrip('=')
                      for k,items in fixture.items() for v in items)
    assert mod.read_snapshot(encoded)==fixture
    mod.assert_preserved(fixture,copy.deepcopy(fixture),key,secrets_map)
    print('PASS: unchanged historical DB and AES-GCM provider secrets survive')
    for name in fixture:
        damaged=copy.deepcopy(fixture);damaged[name][0]+='-lost'
        expect_failure(lambda damaged=damaged:mod.assert_preserved(fixture,damaged,key,secrets_map),
                       'modified '+name+' record')
    damaged=copy.deepcopy(fixture);damaged.pop('token')
    expect_failure(lambda:mod.read_snapshot('\n'.join(k+'='+base64.urlsafe_b64encode(v.encode()).decode().rstrip('=') for k,items in damaged.items() for v in items)),
                   'missing token record')
    damaged=copy.deepcopy(fixture);damaged['user-roles'].pop()
    expect_failure(lambda:mod.assert_preserved(damaged,damaged,key,secrets_map),'incomplete role membership')
    print('PASS: altered/missing fields, tokens, roles, jobs and provider secrets block release')


if __name__=='__main__':
    predecessor_cache_tests()
    build_retry_tests()
    data_tests()
    structural_negative_tests()
    print('PASS: issue #57 upgrade regression and adversarial suite')
