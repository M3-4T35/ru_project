/**
 * Filtre de contenu : noms d'utilisateur (refus) et messages du chat (masquage).
 *
 * Les termes interdits sont lus depuis banned-words.json à la racine du backend
 * (fichier privé, ignoré par git ; format dans banned-words.example.json).
 * La comparaison se fait sur une forme normalisée qui déjoue les accents,
 * le leet speak (l33t -> leet), les séparateurs (a_b-c) et les lettres répétées.
 */
import { readFileSync } from 'fs';
import { join } from 'path';
import { rootDir } from '../config.js';
import logger from './logger.js';

export interface BannedLists {
    /** Interdits n'importe où dans le texte (4 lettres ou plus conseillé). */
    substrings: string[];
    /** Interdits seulement comme mot entier. */
    words: string[];
    /** Nombres interdits comme mot entier. */
    numbers: string[];
}

export type UsernameCheck = { ok: true; username: string } | { ok: false; error: string };

const USERNAME_FORMAT = /^[A-Za-z0-9_-]{3,32}$/;
const LEET: Record<string, string> = { 0: 'o', 1: 'i', 2: 'z', 3: 'e', 4: 'a', 5: 's', 6: 'g', 7: 't', 8: 'b', 9: 'g' };

const stripAccents = (value: string) => value.normalize('NFD').replace(/\p{M}/gu, '');

/** Minuscules, sans accents, leet -> lettres, sans séparateurs. */
const flatten = (value: string) =>
    stripAccents(value)
        .toLowerCase()
        .replace(/[0-9]/g, d => LEET[d])
        .replace(/[^a-z]/g, '');

/** Comme flatten, en fusionnant les lettres répétées (aaab -> ab). */
export const normalize = (value: string) => flatten(value).replace(/(.)\1+/g, '$1');

const keepDigits = (value: string) => stripAccents(value).toLowerCase().replace(/[^a-z0-9]/g, '');

export const createContentFilter = (lists: BannedLists) => {
    const substrings = lists.substrings.map(normalize).filter(Boolean);
    const words = new Set(lists.words.flatMap(w => [w.toLowerCase(), normalize(w)]).filter(Boolean));
    const numbers = new Set(lists.numbers);

    /** Un nom (sans espaces, mots séparés par _ ou -) contient-il un terme interdit ? */
    const nameContainsBanned = (value: string): boolean => {
        const tokens = value.toLowerCase().split(/[_-]+/).filter(Boolean);
        const flat = normalize(value);
        const flatNoDedupe = flatten(value);
        const forms = new Set([flat, keepDigits(value)]);
        for (const t of tokens) {
            forms.add(t);
            forms.add(normalize(t));
            forms.add(keepDigits(t));
        }
        return substrings.some(s => flat.includes(s) || flatNoDedupe.includes(s))
            || [...forms].some(f => words.has(f))
            || tokens.some(t => numbers.has(t))
            || numbers.has(value.replace(/[^0-9]/g, ''));
    };

    /** Un mot isolé d'un message est-il interdit ? */
    const isBannedToken = (token: string): boolean => {
        if (numbers.has(token)) return true;
        const flat = normalize(token);
        if (!flat) return false;
        return words.has(token.toLowerCase())
            || words.has(flat)
            || substrings.some(s => flat.includes(s) || flatten(token).includes(s));
    };

    const validateUsername = (username: unknown): UsernameCheck => {
        if (typeof username !== 'string') {
            return { ok: false, error: 'Nom d\'utilisateur invalide' };
        }
        const trimmed = username.trim();
        if (!USERNAME_FORMAT.test(trimmed)) {
            return {
                ok: false,
                error: 'Nom d\'utilisateur invalide : 3 à 32 caractères, lettres sans accent, chiffres, _ ou - uniquement',
            };
        }
        if ((trimmed.match(/[A-Za-z]/g) ?? []).length < 2) {
            return { ok: false, error: 'Le nom d\'utilisateur doit contenir au moins 2 lettres' };
        }
        if (nameContainsBanned(trimmed)) {
            return { ok: false, error: 'Ce nom d\'utilisateur n\'est pas autorisé' };
        }
        return { ok: true, username: trimmed };
    };

    /** Remplace chaque mot interdit du message par des astérisques. */
    const censorMessage = (text: string): string =>
        text.replace(/[\p{L}\p{N}]+/gu, token => (isBannedToken(token) ? '*'.repeat(token.length) : token));

    return { validateUsername, censorMessage };
};

const loadLists = (file: string): BannedLists => {
    try {
        const data = JSON.parse(readFileSync(file, 'utf8')) as Partial<BannedLists>;
        return { substrings: data.substrings ?? [], words: data.words ?? [], numbers: data.numbers ?? [] };
    } catch {
        logger.warn(`Liste de mots interdits introuvable ou invalide (${file}) : seul le format des noms est vérifié`);
        return { substrings: [], words: [], numbers: [] };
    }
};

const contentFilter = createContentFilter(loadLists(process.env.BANNED_WORDS_FILE || join(rootDir, 'banned-words.json')));

export const { validateUsername, censorMessage } = contentFilter;
