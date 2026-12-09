"""One-off migration for stopped backend/Android installations; never touches Drive.

Use --backend-local for the complete local Docker Compose procedure,
--backend-sql to emit a transaction for psql (ON_ERROR_STOP=1), or
--android PATH to convert an offline SQLite database in place, keeping a backup.
Run before starting the new application. Old clients must remain stopped.
"""
import argparse
import json
import os
import subprocess
import tempfile
from pathlib import Path
import sqlite3
import uuid

KEY = 'MEAL_VISIBILITY_WINDOW_MINUTES'


def migrate_snapshot(snapshot):
    value = snapshot.get('mealVisibilityWindowMinutes')
    if value is None:
        value = next((diet.get('nextMealWindowMinutes') for diet in snapshot.get('diets', []) if diet.get('isActive')), None)
        value = value if type(value) is int and 1 <= value <= 1440 else 90
    if type(value) is not int or not 1 <= value <= 1440:
        raise ValueError('Invalid existing general preference')
    snapshot['mealVisibilityWindowMinutes'] = value
    snapshot['schemaVersion'] = 4
    for diet in snapshot.get('diets', []):
        diet.pop('nextMealWindowMinutes', None)
    return snapshot


def migrate_android(path):
    if not path.is_file():
        raise ValueError('Database does not exist')
    backup = path.with_name(path.name + '.before-meal-window')
    if backup.exists():
        raise ValueError('Backup already exists; inspect it before running again')
    with sqlite3.connect(path) as db:
        version = db.execute('PRAGMA user_version').fetchone()[0]
        if version != 11:
            raise ValueError('Expected Android database version 11')
        with sqlite3.connect(backup) as target:
            db.backup(target)
        db.execute('BEGIN IMMEDIATE')
        stored = db.execute('SELECT value FROM app_config WHERE key = ?', (KEY,)).fetchone()
        active = db.execute('SELECT nextMealWindowMinutes FROM diets WHERE isActive = 1').fetchone()
        value = int(stored[0]) if stored else active[0] if active and 1 <= active[0] <= 1440 else 90
        if not 1 <= value <= 1440:
            raise ValueError('Invalid existing general preference')
        db.execute('INSERT OR REPLACE INTO app_config(key,value) VALUES (?,?)', (KEY, str(value)))
        row = db.execute('SELECT value FROM app_config WHERE key = ?', ('_cloud.workspace',)).fetchone()
        if row:
            state = json.loads(row[0])
            pending = state.get('pending')
            if pending:
                request = pending['request']
                request['snapshot'] = migrate_snapshot(request['snapshot'])
                request['snapshot']['mealVisibilityWindowMinutes'] = value
                request['requestId'] = str(uuid.uuid4())
            db.execute('UPDATE app_config SET value = ? WHERE key = ?', (json.dumps(state), '_cloud.workspace'))
        db.execute('ALTER TABLE diets DROP COLUMN nextMealWindowMinutes')
        # Room validates the converted schema and records its new identity on open.
        db.execute('DROP TABLE IF EXISTS room_master_table')
        db.execute('PRAGMA user_version = 12')
        if db.execute('PRAGMA foreign_key_check').fetchall():
            raise ValueError('Foreign key check failed')
    print('Converted Android database; backup:', backup)


def migrate_backend_local():
    root = Path(__file__).resolve().parents[2]
    endpoint = os.environ.get('DOCKER_HOST') or subprocess.check_output(
        ['docker', 'context', 'inspect', '--format', '{{.Endpoints.docker.Host}}'], text=True
    ).strip()
    if not endpoint.startswith('unix://'):
        raise ValueError('This command requires a local Docker Unix socket')
    compose = ['docker', '--host', endpoint, 'compose', '-f', str(root / 'compose.yaml')]
    running = subprocess.check_output(
        compose + ['ps', '--services', '--status', 'running'], cwd=root, text=True
    ).splitlines()
    if 'postgres' not in running:
        raise ValueError('Start the local PostgreSQL service before migrating')
    parent = root / '.codex' / 'issues' / '45'
    parent.mkdir(parents=True, exist_ok=True)
    folder = Path(tempfile.mkdtemp(prefix='migration-', dir=parent))
    print('Migration files:', folder, flush=True)
    try:
        subprocess.run(compose + ['stop', 'backend'], cwd=root, check=True)
        partial = folder / 'before.dump.partial'
        with partial.open('xb') as output:
            partial.chmod(0o600)
            subprocess.run(compose + ['exec', '-T', 'postgres', 'sh', '-c',
                'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc'],
                cwd=root, stdout=output, check=True)
            output.flush()
            os.fsync(output.fileno())
        with partial.open('rb') as source:
            subprocess.run(compose + ['exec', '-T', 'postgres', 'pg_restore', '--list'],
                cwd=root, stdin=source, stdout=subprocess.DEVNULL, check=True)
        backup = folder / 'before.dump'
        partial.rename(backup)
        print('Backup verified:', backup, flush=True)
        (folder / 'migrate.sql').write_text(BACKEND_SQL)
        subprocess.run(compose + ['exec', '-T', 'postgres', 'sh', '-c',
            'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v ON_ERROR_STOP=1'],
            cwd=root, input=BACKEND_SQL, text=True, check=True)
        if 'backend' in running:
            subprocess.run(compose + ['start', '--wait', '--wait-timeout', '120', 'backend'],
                cwd=root, check=True)
        print('Migration completed. Backup retained at:', backup, flush=True)
    except (subprocess.CalledProcessError, OSError):
        print('Migration interrupted; backend is not automatically restarted on failure.', flush=True)
        print('Keep the migration files for diagnosis:', folder, flush=True)
        raise


BACKEND_SQL = r"""BEGIN;
LOCK TABLE cloud_workspaces IN ACCESS EXCLUSIVE MODE;
CREATE TEMP TABLE meal_window_migration ON COMMIT DROP AS
SELECT account_id, payload::jsonb AS snapshot FROM cloud_workspaces
WHERE (payload::jsonb->>'schemaVersion')::int < 4;
UPDATE meal_window_migration SET snapshot = jsonb_set(snapshot, '{mealVisibilityWindowMinutes}',
    COALESCE(NULLIF(snapshot->'mealVisibilityWindowMinutes', 'null'::jsonb),
        (SELECT to_jsonb((d->>'nextMealWindowMinutes')::int)
         FROM jsonb_array_elements(snapshot->'diets') d
         WHERE d->>'isActive' = 'true' AND (d->>'nextMealWindowMinutes')::int BETWEEN 1 AND 1440 LIMIT 1), '90'::jsonb));
DO $$ BEGIN
IF EXISTS (SELECT 1 FROM meal_window_migration WHERE
    (snapshot->>'mealVisibilityWindowMinutes')::int NOT BETWEEN 1 AND 1440)
THEN RAISE EXCEPTION 'Invalid general preference'; END IF;
END $$;
UPDATE cloud_workspaces w SET revision = revision + 1,
    payload = (jsonb_set(jsonb_set(m.snapshot, '{schemaVersion}', '4'), '{diets}',
        COALESCE((SELECT jsonb_agg(d - 'nextMealWindowMinutes') FROM jsonb_array_elements(m.snapshot->'diets') d), '[]'::jsonb)))::text
FROM meal_window_migration m WHERE w.account_id = m.account_id;
COMMIT;
"""

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument('--android', type=Path)
    group.add_argument('--backend-sql', action='store_true')
    group.add_argument('--backend-local', action='store_true',
        help='Stop local Compose backend, back up PostgreSQL, migrate and restart if previously running')
    args = parser.parse_args()
    if args.backend_local:
        migrate_backend_local()
    elif args.backend_sql:
        print(BACKEND_SQL)
    else:
        migrate_android(args.android)
