import { createContentFilter } from './contentFilter.js';

// Mots factices : la vraie liste vit dans banned-words.json (ignoré par git).
const filter = createContentFilter({
    substrings: ['zorglub', 'bidule'],
    words: ['nak', 'pouet'],
    numbers: ['999'],
});

describe('contentFilter.validateUsername', () => {
    it.each(['mates', 'Tux_Lover', 'Jean-Luc42', 'technique', 'nakama'])('accepte %s', (name) => {
        expect(filter.validateUsername(name)).toEqual({ ok: true, username: name });
    });

    it.each([
        ['ab', 'trop court'],
        ['a'.repeat(33), 'trop long'],
        ['jean luc', 'espace'],
        ['émilie', 'accent'],
        ['<b>x</b>', 'html'],
        ['123456', 'pas assez de lettres'],
    ])('refuse %s (%s)', (name) => {
        expect(filter.validateUsername(name).ok).toBe(false);
    });

    it.each(['zorglub', 'xZorglubx', 'z0rglu8', 'z_o_r_g_l_u_b', 'zoorrglub', 'nak', 'Nak_King', 'pouet-pouet', 'Leo_999'])(
        'refuse le terme interdit %s', (name) => {
            expect(filter.validateUsername(name)).toEqual({ ok: false, error: expect.stringContaining('pas autorisé') });
        });

    it('refuse une valeur non textuelle', () => {
        expect(filter.validateUsername(undefined).ok).toBe(false);
    });
});

describe('contentFilter.censorMessage', () => {
    it('masque les mots interdits en gardant la longueur', () => {
        expect(filter.censorMessage('salut zorglub !')).toBe('salut ******* !');
        expect(filter.censorMessage('NAK et pouet')).toBe('*** et *****');
        expect(filter.censorMessage('des zorglubs, z0rglub')).toBe('des ********, *******');
    });

    it('masque les nombres interdits seulement en mot entier', () => {
        expect(filter.censorMessage('code 999 ou 9999')).toBe('code *** ou 9999');
    });

    it('ne touche pas aux mots légitimes', () => {
        const text = 'On se retrouve au RU à 12h ? Le menu a l\'air top, nakama.';
        expect(filter.censorMessage(text)).toBe(text);
    });

    it('gère les accents', () => {
        expect(filter.censorMessage('bïdule')).toBe('******');
    });
});
