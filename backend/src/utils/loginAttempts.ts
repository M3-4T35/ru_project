/**
 * Anti-brute-force par compte, en complément de la limite par IP (app.ts) :
 * une attaque répartie sur de nombreuses IP reste limitée à MAX_FAILURES
 * essais par compte et par fenêtre. Compteur en mémoire (une seule instance
 * de l'API), remis à zéro à la première connexion réussie.
 */
export const MAX_FAILURES = 10;
export const WINDOW_MS = 15 * 60 * 1000;

interface Attempts { failures: number; firstFailureAt: number }

const attempts = new Map<string, Attempts>();

const key = (username: string) => username.trim().toLowerCase();

const current = (username: string, now: number): Attempts | undefined => {
    const entry = attempts.get(key(username));
    if (entry && now - entry.firstFailureAt >= WINDOW_MS) {
        attempts.delete(key(username));
        return undefined;
    }
    return entry;
};

/** Secondes avant de pouvoir réessayer, ou 0 si le compte n'est pas bloqué. */
export const lockedFor = (username: string, now = Date.now()): number => {
    const entry = current(username, now);
    if (!entry || entry.failures < MAX_FAILURES) return 0;
    return Math.ceil((entry.firstFailureAt + WINDOW_MS - now) / 1000);
};

export const recordFailure = (username: string, now = Date.now()): void => {
    const entry = current(username, now);
    if (entry) entry.failures += 1;
    else attempts.set(key(username), { failures: 1, firstFailureAt: now });
    // Évite une croissance illimitée si l'on tente des milliers de noms
    if (attempts.size > 10_000) {
        for (const [k, v] of attempts) if (now - v.firstFailureAt >= WINDOW_MS) attempts.delete(k);
    }
};

export const recordSuccess = (username: string): void => {
    attempts.delete(key(username));
};

/** Pour les tests. */
export const resetLoginAttempts = (): void => attempts.clear();
