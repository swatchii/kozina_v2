-- Recipe photography, vendored locally with its attribution.
--
-- Photos are openly licensed (CC BY, CC BY-SA, CC0 or public domain) and stored under
-- apps/web/public/recipes so the app never hotlinks a third party. The title, author, licence and
-- source page travel with every photo: a recipe image is only valid when its attribution is known.
-- Regenerate with infra/dev/fetch-recipe-images.ps1, then optimise with infra/dev/optimise-recipe-images.ps1.

alter table recipes
    add column image_credit      varchar(320),
    add column image_source_url  varchar(500),
    add column image_license     varchar(60),
    add column image_license_url varchar(500);

-- An image without attribution is not allowed: no unattributed photos, ever.
alter table recipes
    add constraint ck_recipes_image_attribution check (
        image_url is null or (
            image_credit is not null and image_source_url is not null and
            image_license is not null and image_license_url is not null
        )
    );

update recipes set
    image_url         = '/recipes/amlou-khobz.jpg',
    image_credit      = 'Moroccan breakfast with khlii eggs tagine, amlou, olive oil and tea - Al-Hamazi',
    image_source_url  = 'https://commons.wikimedia.org/wiki/File:Moroccan_breakfast_with_khlii_eggs_tagine_amlou_olive_oil_and_tea.jpg',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'amlou-khobz';

update recipes set
    image_url         = '/recipes/assida.jpg',
    image_credit      = 'Asida - Tunisian Breakfast - Rusty Clark ~ 100K Photos',
    image_source_url  = 'https://www.flickr.com/photos/23206546@N04/10438954693',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'assida';

update recipes set
    image_url         = '/recipes/baghrir.jpg',
    image_credit      = 'Baghrir avec sucre 2 - Sabah HAANA',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=56876976',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'baghrir';

update recipes set
    image_url         = '/recipes/bakoula.jpg',
    image_credit      = 'Spinach stew, Turkish style - E4024',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=52349536',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'bakoula';

update recipes set
    image_url         = '/recipes/batbout-thon.jpg',
    image_credit      = 'Batbout - Mostafa Zerig',
    image_source_url  = 'https://commons.wikimedia.org/wiki/File:Batbout.jpg',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'batbout-thon';

update recipes set
    image_url         = '/recipes/bissara.jpg',
    image_credit      = 'Bissara Moroccan split pea and fava bean soup - Ruby Josephine Smith',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=89183014',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'bissara';

update recipes set
    image_url         = '/recipes/chorba-poulet.jpg',
    image_credit      = 'Ready kurban chorba - Biso',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=8460336',
    image_license     = 'CC BY 3.0',
    image_license_url = 'https://creativecommons.org/licenses/by/3.0/'
where slug = 'chorba-poulet';

update recipes set
    image_url         = '/recipes/couscous-legumes.jpg',
    image_credit      = 'Vegetable Stew for Couscous Royale - avlxyz',
    image_source_url  = 'https://www.flickr.com/photos/10559879@N00/4721104772',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'couscous-legumes';

update recipes set
    image_url         = '/recipes/couscous-poulet.jpg',
    image_credit      = 'Chicken couscous in Tangier - Ypsilon from Finland',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=114816526',
    image_license     = 'CC0',
    image_license_url = 'https://creativecommons.org/publicdomain/zero/1.0/deed.en'
where slug = 'couscous-poulet';

update recipes set
    image_url         = '/recipes/couscous-tfaya.jpg',
    image_credit      = 'Moroccan couscous of tfaya - Samarrows',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=128507593',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'couscous-tfaya';

update recipes set
    image_url         = '/recipes/crevettes-pil-pil.jpg',
    image_credit      = 'Gambas Pil Pil - Benreis',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=22714462',
    image_license     = 'CC BY-SA 3.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/3.0/'
where slug = 'crevettes-pil-pil';

update recipes set
    image_url         = '/recipes/foie-chermoula.jpg',
    image_credit      = 'Boulfaf 4 - مصطفى ملو',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=162234698',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'foie-chermoula';

update recipes set
    image_url         = '/recipes/ftour-zitoune.jpg',
    image_credit      = 'Oualidia, Casablanca-Settat region, Morocco Oct 2023, simple Moroccan breakfast - lids off - Sharon Hahn Darlin',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=139407991',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'ftour-zitoune';

update recipes set
    image_url         = '/recipes/gratin-chou-fleur.jpg',
    image_credit      = 'Cauliflower Gratin - jenarrr',
    image_source_url  = 'https://www.flickr.com/photos/66961498@N05/9921633305',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'gratin-chou-fleur';

update recipes set
    image_url         = '/recipes/harcha.jpg',
    image_credit      = 'Harcha (Homemade) - Tamorlan',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=10111358',
    image_license     = 'CC BY-SA 3.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/3.0/'
where slug = 'harcha';

update recipes set
    image_url         = '/recipes/harira.jpg',
    image_credit      = 'Liat Portal for Foodie Disorder - Harira soup - HaJunkiyada',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=181496321',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'harira';

update recipes set
    image_url         = '/recipes/hssoua-belboula.jpg',
    image_credit      = 'Barley Porridge - delta_avi_delta',
    image_source_url  = 'https://www.flickr.com/photos/18531503@N00/519474522',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'hssoua-belboula';

update recipes set
    image_url         = '/recipes/jben-olives-miel.jpg',
    image_credit      = 'JBEN N°2 - Ennemonde',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=146803804',
    image_license     = 'CC0',
    image_license_url = 'https://creativecommons.org/publicdomain/zero/1.0/deed.en/'
where slug = 'jben-olives-miel';

update recipes set
    image_url         = '/recipes/kefta-pommes-de-terre.jpg',
    image_credit      = 'Kefta - fred_v',
    image_source_url  = 'https://www.flickr.com/photos/8514720@N04/4971298135',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'kefta-pommes-de-terre';

update recipes set
    image_url         = '/recipes/kefta-riz.jpg',
    image_credit      = 'Hummus, kefta and rice, Chez Farhat, 10 Rue Raymond Losserand, Paris 001 - Guilhem Vellut from Paris, France',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=54660995',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'kefta-riz';

update recipes set
    image_url         = '/recipes/lentilles-marocaine.jpg',
    image_credit      = 'lentil stew with harissa - gunstreet.girl',
    image_source_url  = 'https://www.flickr.com/photos/35498711@N04/15051907718',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'lentilles-marocaine';

update recipes set
    image_url         = '/recipes/loubia.jpg',
    image_credit      = 'Baba ghanoush and loubia b''zeit - Francisco Antunes',
    image_source_url  = 'https://www.flickr.com/photos/60721972@N00/6621994105',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'loubia';

update recipes set
    image_url         = '/recipes/maakouda.jpg',
    image_credit      = 'Maakouda - Jeouit',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=33979251',
    image_license     = 'CC BY-SA 3.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/3.0/'
where slug = 'maakouda';

update recipes set
    image_url         = '/recipes/msemen.jpg',
    image_credit      = 'Msemmen - Juan Emilio Prades Bel',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=44379753',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'msemen';

update recipes set
    image_url         = '/recipes/oeufs-cumin-khobz.jpg',
    image_credit      = 'boiled eggs - vanessa lollipop',
    image_source_url  = 'https://www.flickr.com/photos/58450786@N05/8562009028',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'oeufs-cumin-khobz';

update recipes set
    image_url         = '/recipes/omelette-epinards.jpg',
    image_credit      = 'Spinach omelette - mdid',
    image_source_url  = 'https://www.flickr.com/photos/58246614@N00/3278835124',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'omelette-epinards';

update recipes set
    image_url         = '/recipes/omelette-tomates.jpg',
    image_credit      = 'Artichoke, feta and tomato omelette - Ruth and Dave',
    image_source_url  = 'https://www.flickr.com/photos/95142644@N00/2258994841',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'omelette-tomates';

update recipes set
    image_url         = '/recipes/pates-thon.jpg',
    image_credit      = 'Tuna Pasta - ~MVI~ (warped)',
    image_source_url  = 'https://www.flickr.com/photos/20119750@N00/3927667353',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'pates-thon';

update recipes set
    image_url         = '/recipes/pates-tomate.jpg',
    image_credit      = 'Pasta, Tomato Sauce, Parmesan (4365945848) - Katrin Gilger',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=89958559',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'pates-tomate';

update recipes set
    image_url         = '/recipes/pois-chiches-epinards.jpg',
    image_credit      = 'Chickpea and Spinach Stew - Rooey202',
    image_source_url  = 'https://www.flickr.com/photos/50284194@N00/5160746327',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'pois-chiches-epinards';

update recipes set
    image_url         = '/recipes/pois-chiches-harissa.jpg',
    image_credit      = 'Chickpea stew, cous cous, harissa, and huacatay pesto - T.Tseng',
    image_source_url  = 'https://www.flickr.com/photos/68147320@N02/15514378590',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'pois-chiches-harissa';

update recipes set
    image_url         = '/recipes/poisson-chermoula-four.jpg',
    image_credit      = 'Moroccan fish dish - Abdeaitali',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=74042189',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'poisson-chermoula-four';

update recipes set
    image_url         = '/recipes/poulet-mhamer.jpg',
    image_credit      = 'roasted chicken + potatoes - nyaa_birdies_perch',
    image_source_url  = 'https://www.flickr.com/photos/94862897@N00/5869503166',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'poulet-mhamer';

update recipes set
    image_url         = '/recipes/rfissa.jpg',
    image_credit      = 'Moroccan Rfissa in Ifrane - Anass Sedrati',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=129878015',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'rfissa';

update recipes set
    image_url         = '/recipes/riz-crevettes.webp',
    image_credit      = 'Japanese fried rice with prawns in a hot stone bowl at Gyoza Douraku in Melbourne - ultrakml',
    image_source_url  = 'https://www.flickr.com/photos/34948727@N00/11017830464',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'riz-crevettes';

update recipes set
    image_url         = '/recipes/riz-poulet-legumes.jpg',
    image_credit      = 'Delicious food - hot chicken with rice - photosteve101',
    image_source_url  = 'https://www.flickr.com/photos/42931449@N07/5260510345',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'riz-poulet-legumes';

update recipes set
    image_url         = '/recipes/riz-thon-legumes.jpg',
    image_credit      = 'Tuna Rice - Usodesita',
    image_source_url  = 'https://www.flickr.com/photos/7252036@N05/494820691',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'riz-thon-legumes';

update recipes set
    image_url         = '/recipes/salade-lentilles.jpg',
    image_credit      = 'Lentil Salad KCI_1361 - kurmanstaff',
    image_source_url  = 'https://www.flickr.com/photos/62558987@N07/11740627065',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'salade-lentilles';

update recipes set
    image_url         = '/recipes/salade-marocaine-oeufs.jpg',
    image_credit      = 'tomato salad - stu_spivack',
    image_source_url  = 'https://www.flickr.com/photos/35034346243@N01/301627596',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'salade-marocaine-oeufs';

update recipes set
    image_url         = '/recipes/sardines-farcies.jpg',
    image_credit      = 'Sardines stuffed with pastirma, fetta, pinenuts AUD10 - Gigibaba - avlxyz',
    image_source_url  = 'https://www.flickr.com/photos/10559879@N00/3578602054',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'sardines-farcies';

update recipes set
    image_url         = '/recipes/saumon-riz-epinards.jpg',
    image_credit      = 'Salmon, spinach, yellow squash, rice - Social Geek',
    image_source_url  = 'https://www.flickr.com/photos/26621831@N04/3658810182',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'saumon-riz-epinards';

update recipes set
    image_url         = '/recipes/seffa-poulet.jpg',
    image_credit      = 'Moroccan Seffa - Houssain tork',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=87146026',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'seffa-poulet';

update recipes set
    image_url         = '/recipes/soupe-legumes.jpg',
    image_credit      = 'Free clear vegetable soup bowl',
    image_source_url  = 'https://www.rawpixel.com/image/5924545/photo-image-public-domain-food-water',
    image_license     = 'CC0',
    image_license_url = 'https://creativecommons.org/publicdomain/zero/1.0/'
where slug = 'soupe-legumes';

update recipes set
    image_url         = '/recipes/soupe-lentilles.jpg',
    image_credit      = 'Red Lentil Soup - Creamy - bobjudge',
    image_source_url  = 'https://www.flickr.com/photos/8286199@N08/3210281474',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'soupe-lentilles';

update recipes set
    image_url         = '/recipes/tajine-agneau-petits-pois.jpg',
    image_credit      = 'lamb tagine - stu_spivack',
    image_source_url  = 'https://www.flickr.com/photos/35034346243@N01/5972313844',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'tajine-agneau-petits-pois';

update recipes set
    image_url         = '/recipes/tajine-boeuf-pruneaux.jpg',
    image_credit      = 'beef tagine with prunes - Paul Keller',
    image_source_url  = 'https://www.flickr.com/photos/18259771@N00/4508596669',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'tajine-boeuf-pruneaux';

update recipes set
    image_url         = '/recipes/tajine-courgettes-pois-chiches.jpg',
    image_credit      = 'Vegetable Tagine - Turajski',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=36238629',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'tajine-courgettes-pois-chiches';

update recipes set
    image_url         = '/recipes/tajine-kefta.jpg',
    image_credit      = 'Kefta Tagine - IainCameron',
    image_source_url  = 'https://www.flickr.com/photos/67872859@N00/16950553630',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'tajine-kefta';

update recipes set
    image_url         = '/recipes/tajine-oeufs-legumes.jpg',
    image_credit      = 'Shakshuka by Calliopejen1 - Calliopejen1',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=39264308',
    image_license     = 'CC BY-SA 3.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/3.0/'
where slug = 'tajine-oeufs-legumes';

update recipes set
    image_url         = '/recipes/tajine-poisson-legumes.jpg',
    image_credit      = 'Moroccan fish tagine - missy & the universe',
    image_source_url  = 'https://www.flickr.com/photos/33598632@N00/3566950835',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'tajine-poisson-legumes';

update recipes set
    image_url         = '/recipes/tajine-poulet-citron.webp',
    image_credit      = 'Chicken Tagine with Olives and Lemon - Girl Interrupted Eating',
    image_source_url  = 'https://www.flickr.com/photos/35468144810@N01/4116001464',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'tajine-poulet-citron';

update recipes set
    image_url         = '/recipes/tajine-poulet-legumes.jpg',
    image_credit      = 'Chicken Tagine - Marrakech, Morocco - David Berkowitz',
    image_source_url  = 'https://www.flickr.com/photos/25897810@N00/8138968477',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'tajine-poulet-legumes';

update recipes set
    image_url         = '/recipes/tajine-sardines.jpg',
    image_credit      = 'grilled sardines with wild sauteed spinach, grilled tomatoes, olives lemon zest and fried potatoes - Paul Keller',
    image_source_url  = 'https://www.flickr.com/photos/18259771@N00/4508613151',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'tajine-sardines';

update recipes set
    image_url         = '/recipes/taktouka.jpg',
    image_credit      = 'Matboha - Chubbychef',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=3108225',
    image_license     = 'CC BY-SA 4.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/4.0/'
where slug = 'taktouka';

update recipes set
    image_url         = '/recipes/tanjia.jpg',
    image_credit      = 'Tanjia, Marrakech - Sar and Ish',
    image_source_url  = 'https://www.flickr.com/photos/54389708@N08/7188140752',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'tanjia';

update recipes set
    image_url         = '/recipes/tofu-saute-riz.jpg',
    image_credit      = 'Curry fried rice with fried tofu (Jhanjay Vegetarian Thai Cuisine, Ballard, Seattle) - bochalla',
    image_source_url  = 'https://www.flickr.com/photos/98627683@N00/4508666583',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'tofu-saute-riz';

update recipes set
    image_url         = '/recipes/tortilla-pommes-de-terre.jpg',
    image_credit      = 'Tortilla Espanola - wlayton',
    image_source_url  = 'https://www.flickr.com/photos/34917178@N08/4908824795',
    image_license     = 'CC BY-SA 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by-sa/2.0/'
where slug = 'tortilla-pommes-de-terre';

update recipes set
    image_url         = '/recipes/yaourt-dattes-miel.jpg',
    image_credit      = 'Yogurt with dates, orange and honey - chispita_666',
    image_source_url  = 'https://www.flickr.com/photos/12477719@N00/5960463984',
    image_license     = 'CC BY 2.0',
    image_license_url = 'https://creativecommons.org/licenses/by/2.0/'
where slug = 'yaourt-dattes-miel';

update recipes set
    image_url         = '/recipes/zaalouk.jpg',
    image_credit      = 'Zaalouk 01 - Arnaud 25',
    image_source_url  = 'https://commons.wikimedia.org/w/index.php?curid=145953420',
    image_license     = 'CC0',
    image_license_url = 'https://creativecommons.org/publicdomain/zero/1.0/deed.en/'
where slug = 'zaalouk';

do $$
begin
    if exists (select 1 from recipes where source = 'SEED' and image_url is null) then
        raise exception 'Every seeded recipe must have an openly licensed photo with attribution';
    end if;
end $$;