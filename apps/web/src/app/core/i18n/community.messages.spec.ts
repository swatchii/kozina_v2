import { COMMUNITY_MESSAGES } from './community.messages';
describe('community translations', () => {
  it('provides every new message in French, Arabic and English', () => {
    const keys = Object.keys(COMMUNITY_MESSAGES.en).sort();
    expect(Object.keys(COMMUNITY_MESSAGES.fr).sort()).toEqual(keys);
    expect(Object.keys(COMMUNITY_MESSAGES.ar).sort()).toEqual(keys);
  });
});
