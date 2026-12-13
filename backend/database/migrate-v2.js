// Add guards to v1 in place, without rebuilding tables referenced by foreign keys.
// SQLite trim(X) only strips plain spaces. Include tabs, line breaks and Unicode spaces.
const spaces = `char(9,10,11,12,13,32,133,160,5760,
    8192,8193,8194,8195,8196,8197,8198,8199,8200,8201,8202,8232,8233,8239,8287,12288,65279)`;

// All SQL fragments are constants. Use the same predicate for existing and future rows.
const guards = [
    ['users', 'display_name', `typeof(NEW.display_name) <> 'text' OR length(trim(NEW.display_name, ${spaces})) = 0`],
    ['conversations', 'name', `NEW.type = 'GROUP' AND
        (typeof(NEW.name) <> 'text' OR length(trim(NEW.name, ${spaces})) = 0)`],
    ['attachments', 'size_bytes', "typeof(NEW.size_bytes) <> 'integer' OR NEW.size_bytes < 0"]
];
const actions = ['INSERT', 'UPDATE'];

function migrateToV2(db) {
    for (const [table, column, invalid] of guards) {
        if (db.prepare(`SELECT 1 FROM ${table} AS NEW WHERE ${invalid} LIMIT 1`).get()) {
            throw new Error(`Invalid ${table}.${column} in v1 database. Migration cancelled.`);
        }
        for (const action of actions) {
            db.exec(`CREATE TRIGGER check_${table}_${action} BEFORE ${action} ON ${table}
                     WHEN ${invalid}
                     BEGIN
                         SELECT RAISE(ABORT, 'Invalid ${table}.${column}');
                     END`);
        }
    }
}

function checkV2Guards(db) {
    const lookup = db.prepare("SELECT 1 FROM sqlite_schema WHERE type = 'trigger' AND tbl_name = ? AND name = ?");
    for (const [table] of guards) {
        for (const action of actions) {
            const name = `check_${table}_${action}`;
            if (!lookup.get(table, name)) throw new Error('Missing StudyTalk trigger: ' + name);
        }
    }
}

module.exports = { migrateToV2, checkV2Guards };
