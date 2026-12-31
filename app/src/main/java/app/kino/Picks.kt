package app.kino

/** Hand-picked channels, for moods the catalogue has no genre for. Only the ids are read; the names are for people. */
object Picks {
    val KUNG_FU = ids("""
        tt0070034 Enter the Dragon, tt0068767 Fist of Fury, tt0068935 The Way of the Dragon, tt0067824 The Big Boss,
        tt0078243 The 36th Chamber of Shaolin, tt0077559 Five Deadly Venoms, tt0080179 Drunken Master, tt0078252 Snake in the Eagle's Shadow,
        tt0089374 Police Story, tt0104558 Police Story 3: Super Cop, tt0085127 Project A, tt0087578 Wheels on Meals, tt0091431 Armour of God,
        tt0103285 Once Upon a Time in China, tt0105839 Once Upon a Time in China II, tt0110200 Fist of Legend, tt0108148 Iron Monkey,
        tt0108281 Tai-Chi Master, tt0111800 Wing Chun, tt0085211 The Prodigal Son, tt0090956 Eastern Condors,
        tt0190332 Crouching Tiger, Hidden Dragon, tt0299977 Hero, tt0385004 House of Flying Daggers, tt0373074 Kung Fu Hustle,
        tt0286112 Shaolin Soccer, tt0446059 Fearless, tt1220719 Ip Man, tt1386932 Ip Man 2, tt2888046 Ip Man 3, tt1462900 The Grandmaster,
        tt0478024 Kill Zone, tt0992911 Flash Point, tt0368909 Ong-Bak: The Thai Warrior, tt1899353 The Raid: Redemption, tt2265171 The Raid 2,
        tt0072913 Master of the Flying Guillotine, tt0059079 Come Drink with Me, tt0061597 One-Armed Swordsman, tt1718199 Dragon,
        tt0092675 Bloodsport, tt0111512 Drunken Master II
    """)

    val CYBERPUNK = ids("""
        tt0083658 Blade Runner, tt1856101 Blade Runner 2049, tt0094625 Akira, tt0113568 Ghost in the Shell, tt0347246 Ghost in the Shell 2: Innocence,
        tt1219827 Ghost in the Shell, tt0133093 The Matrix, tt0234215 The Matrix Reloaded, tt0242653 The Matrix Revolutions, tt0093870 RoboCop,
        tt0100502 RoboCop 2, tt0100802 Total Recall, tt0114558 Strange Days, tt0113481 Johnny Mnemonic, tt0120907 eXistenZ, tt0118929 Dark City,
        tt0084827 Tron, tt1104001 Tron: Legacy, tt0181689 Minority Report, tt0405296 A Scanner Darkly, tt0437086 Alita: Battle Angel,
        tt6499752 Upgrade, tt1343727 Dredd, tt0113492 Judge Dredd, tt0088247 The Terminator, tt0103064 Terminator 2: Judgment Day,
        tt0086541 Videodrome, tt0096251 Tetsuo: The Iron Man, tt0082340 Escape from New York, tt0113243 Hackers, tt0104692 The Lawnmower Man,
        tt0119794 Nirvana, tt0293416 Metropolis, tt0851578 Paprika, tt0119177 Gattaca, tt0119116 The Fifth Element, tt0139809 The Thirteenth Floor,
        tt0088846 Brazil, tt1535108 Elysium, tt1677720 Ready Player One, tt0470752 Ex Machina, tt1053424 Repo Men, tt0099740 Hardware
    """)

    val PERIOD = ids("""
        tt0414387 Pride & Prejudice, tt0114388 Sense and Sensibility, tt9214832 Emma., tt0116191 Emma, tt0114117 Persuasion, tt3281548 Little Women,
        tt0110367 Little Women, tt0072684 Barry Lyndon, tt0086879 Amadeus, tt0094947 Dangerous Liaisons, tt0106226 The Age of Innocence,
        tt0091867 A Room with a View, tt0104454 Howards End, tt0107943 The Remains of the Day, tt5083738 The Favourite, tt0422720 Marie Antoinette,
        tt0864761 The Duchess, tt0127536 Elizabeth, tt0138097 Shakespeare in Love, tt0783233 Atonement, tt1229822 Jane Eyre,
        tt0104181 Wuthering Heights, tt2935476 Far from the Madding Crowd, tt1781769 Anna Karenina, tt0107822 The Piano,
        tt8613070 Portrait of a Lady on Fire, tt0110428 The Madness of King George, tt1504320 The King's Speech,
        tt0311113 Master and Commander: The Far Side of the World, tt0104691 The Last of the Mohicans, tt0217505 Gangs of New York,
        tt0280707 Gosford Park, tt0057091 The Leopard, tt0080009 Tess, tt0467200 The Other Boleyn Girl, tt0962736 The Young Victoria,
        tt0810784 Bright Star, tt2404181 Belle, tt0335119 Girl with a Pearl Earring, tt5776858 Phantom Thread, tt1276419 A Royal Affair,
        tt0482571 The Prestige
    """)

    val HEIST = ids("""
        tt0113277 Heat, tt0240772 Ocean's Eleven, tt0349903 Ocean's Twelve, tt0496806 Ocean's Thirteen, tt0054135 Ocean's Eleven,
        tt5164214 Ocean's Eight, tt0064505 The Italian Job, tt0317740 The Italian Job, tt0454848 Inside Man, tt0105236 Reservoir Dogs,
        tt0048021 Rififi, tt0049406 The Killing, tt0042208 The Asphalt Jungle, tt0083190 Thief, tt0252503 Heist, tt0227445 The Score,
        tt0155267 The Thomas Crown Affair, tt0063688 The Thomas Crown Affair, tt0137494 Entrapment, tt0208092 Snatch,
        tt0120735 Lock, Stock and Two Smoking Barrels, tt0203119 Sexy Beast, tt0840361 The Town, tt0102685 Point Break, tt0072890 Dog Day Afternoon,
        tt0070735 The Sting, tt0119396 Jackie Brown, tt0120780 Out of Sight, tt5439796 Logan Lucky, tt3890160 Baby Driver,
        tt2582782 Hell or High Water, tt4218572 Widows, tt0200465 The Bank Job, tt1259528 Den of Thieves, tt1670345 Now You See Me,
        tt1375666 Inception, tt0478970 Ant-Man, tt0095159 A Fish Called Wanda, tt0100449 Quick Change, tt0048281 The Ladykillers,
        tt0072251 The Taking of Pelham One Two Three, tt0058672 Topkapi, tt0060522 How to Steal a Million, tt0117603 Set It Off,
        tt0102070 Hudson Hawk, tt0120188 Three Kings, tt1488606 Triple Frontier, tt6212478 American Animals, tt0068718 The Hot Rock,
        tt0065531 The Red Circle
    """)

    val WHODUNNIT = ids("""
        tt8946378 Knives Out, tt11564570 Glass Onion, tt14364480 Wake Up Dead Man, tt0071877 Murder on the Orient Express,
        tt3402236 Murder on the Orient Express, tt0077413 Death on the Nile, tt7657566 Death on the Nile, tt22687790 A Haunting in Venice,
        tt0083908 Evil Under the Sun, tt0081163 The Mirror Crack'd, tt0094669 Appointment with Death, tt0037515 And Then There Were None,
        tt0051201 Witness for the Prosecution, tt0088930 Clue, tt0074937 Murder by Death, tt0280707 Gosford Park, tt0070291 The Last of Sheila,
        tt0069281 Sleuth, tt0083806 Deathtrap, tt13640696 See How They Run, tt0091605 The Name of the Rose, tt0988045 Sherlock Holmes,
        tt1515091 Sherlock Holmes: A Game of Shadows, tt0090357 Young Sherlock Holmes, tt0066249 The Private Life of Sherlock Holmes,
        tt3168230 Mr. Holmes, tt7846844 Enola Holmes, tt14641788 Enola Holmes 2, tt1618434 Murder Mystery, tt15255288 Murder Mystery 2,
        tt0025878 The Thin Man, tt0027260 After the Thin Man, tt0037008 Laura, tt0038577 Green for Danger, tt0030341 The Lady Vanishes,
        tt0047396 Rear Window, tt0046912 Dial M for Murder, tt0283832 8 Women, tt1869347 Crooked House, tt0107507 Manhattan Murder Mystery,
        tt0033870 The Maltese Falcon, tt0393109 Brick, tt0373469 Kiss Kiss Bang Bang, tt14138650 The Pale Blue Eye,
        tt12001534 The Thursday Murder Club, tt0052905 The Hound of the Baskervilles, tt0353969 Memories of Murder
    """)

    val BAD_MOVIES = ids("""
        tt0368226 The Room, tt0105643 Troll 2, tt0052077 Plan 9 from Outer Space, tt1316037 Birdemic: Shock and Terror, tt2724064 Sharknado,
        tt3062074 Sharknado 2: The Second One, tt0060666 Manos: The Hands of Fate, tt0185183 Battlefield Earth, tt0092549 Miami Connection,
        tt0095560 Mac and Me, tt0118688 Batman & Robin, tt0327554 Catwoman, tt0450345 The Wicker Man, tt0949731 The Happening,
        tt0108255 Super Mario Bros., tt0111301 Street Fighter, tt0119707 Mortal Kombat: Annihilation, tt0114436 Showgirls, tt0091225 Howard the Duck,
        tt0093300 Jaws: The Revenge, tt0094074 Superman IV: The Quest for Peace, tt5697572 Cats, tt1981128 Geostorm, tt5834426 Moonfall,
        tt0118615 Anaconda, tt0139414 Lake Placid, tt0149261 Deep Blue Sea, tt0417148 Snakes on a Plane, tt0046248 Robot Monster,
        tt0080391 Attack of the Killer Tomatoes!, tt0095444 Killer Klowns from Outer Space, tt0090190 The Toxic Avenger, tt0107387 Leprechaun,
        tt0211443 Jason X, tt0190374 Dungeons & Dragons, tt0093507 Masters of the Universe, tt0081777 Xanadu, tt0115624 Barb Wire,
        tt0093146 Hard Ticket to Hawaii, tt0298814 The Core, tt0070948 Zardoz, tt0058548 Santa Claus Conquers the Martians, tt0299930 Gigli,
        tt0118589 Glitter, tt5108870 Morbius, tt11057302 Madame Web, tt0089243 Gymkata, tt1098327 Dragonball: Evolution, tt1843303 The VelociPastor
    """)

    val CARTOONS = ids("""
        tt0081933 The Smurfs, tt0085033 Inspector Gadget, tt0126158 He-Man and the Masters of the Universe, tt0126171 She-Ra: Princess of Power,
        tt0088631 ThunderCats, tt0131613 Teenage Mutant Ninja Turtles, tt0092345 DuckTales, tt0096557 Chip 'n Dale: Rescue Rangers,
        tt0098924 TaleSpin, tt0101076 Darkwing Duck, tt0108783 Gargoyles, tt0090506 The Real Ghostbusters, tt0084972 Alvin & the Chipmunks,
        tt0085011 Dungeons & Dragons, tt0081848 Danger Mouse, tt0088500 Count Duckula, tt0122356 The Mysterious Cities of Gold,
        tt0094469 Garfield and Friends, tt0086764 Muppet Babies, tt0098929 Tiny Toon Adventures, tt0105941 Animaniacs, tt0112123 Pinky and the Brain,
        tt0103562 Taz-Mania, tt0103359 Batman: The Animated Series, tt0115378 Superman: The Animated Series, tt0147746 Batman Beyond, tt0103584 X-Men,
        tt0098763 Captain Planet and the Planeteers, tt0101188 Rugrats, tt0101084 Doug, tt0115200 Hey Arnold!, tt0106115 Rocko's Modern Life,
        tt0108684 Aaahh!!! Real Monsters, tt0131664 The Angry Beavers, tt0154061 CatDog, tt0206512 SpongeBob SquarePants,
        tt0115157 Dexter's Laboratory, tt0118360 Johnny Bravo, tt0118289 Cow and Chicken, tt0175058 The Powerpuff Girls, tt0184111 Ed, Edd n Eddy,
        tt0220880 Courage the Cowardly Dog, tt0168366 Pokémon, tt0126170 Recess, tt0108847 The Magic School Bus, tt0094531 A Pup Named Scooby-Doo,
        tt0083780 Dogtanian and the Three Muskehounds, tt0086817 Transformers, tt0086719 G.I. Joe: A Real American Hero,
        tt0112175 Spider-Man: The Animated Series
    """)

    val DYSTOPIA = ids("""
        tt0206634 Children of Men, tt0087803 1984, tt0088846 Brazil, tt0060390 Fahrenheit 451, tt0066921 A Clockwork Orange, tt0066434 THX 1138,
        tt0074812 Logan's Run, tt0070723 Soylent Green, tt0017136 Metropolis, tt0063442 Planet of the Apes, tt1318514 Rise of the Planet of the Apes,
        tt2103281 Dawn of the Planet of the Apes, tt3450958 War for the Planet of the Apes, tt0079501 Mad Max, tt0082694 The Road Warrior,
        tt0089530 Mad Max Beyond Thunderdome, tt1392190 Mad Max: Fury Road, tt12037194 Furiosa: A Mad Max Saga, tt1392170 The Hunger Games,
        tt1951264 The Hunger Games: Catching Fire, tt1951265 The Hunger Games: Mockingjay - Part 1, tt1951266 The Hunger Games: Mockingjay - Part 2,
        tt0266308 Battle Royale, tt0434409 V for Vendetta, tt0238380 Equilibrium, tt1706620 Snowpiercer, tt0898367 The Road,
        tt1037705 The Book of Eli, tt0114746 12 Monkeys, tt0082340 Escape from New York, tt0093894 The Running Man, tt0073631 Rollerball,
        tt0096256 They Live, tt0119177 Gattaca, tt0399201 The Island, tt1334260 Never Let Me Go, tt3464902 The Lobster, tt1136608 District 9,
        tt1637688 In Time, tt1840309 Divergent, tt1790864 The Maze Runner, tt0435651 The Giver, tt0106697 Demolition Man, tt0387808 Idiocracy,
        tt0910970 WALL·E, tt0101700 Delicatessen, tt0072730 A Boy and His Dog, tt0099731 The Handmaid's Tale, tt0114898 Waterworld,
        tt2184339 The Purge, tt0462335 High-Rise, tt1483013 Oblivion, tt17279496 Civil War, tt8228288 The Platform
    """)

    val FEEL_GOOD = ids("""
        tt1109624 Paddington, tt4468740 Paddington 2, tt0211915 Amélie, tt0449059 Little Miss Sunshine, tt1675434 The Intouchables,
        tt0109830 Forrest Gump, tt0332379 School of Rock, tt2883512 Chef, tt3544112 Sing Street, tt1980929 Begin Again, tt0249462 Billy Elliot,
        tt0119164 The Full Monty, tt0286499 Bend It Like Beckham, tt0107048 Groundhog Day, tt0091042 Ferris Bueller's Day Off,
        tt0093779 The Princess Bride, tt0094737 Big, tt0088763 Back to the Future, tt0795421 Mamma Mia!, tt0045152 Singin' in the Rain,
        tt0059742 The Sound of Music, tt0038650 It's a Wonderful Life, tt0107614 Mrs. Doubtfire, tt0105417 Sister Act, tt0106611 Cool Runnings,
        tt0112431 Babe, tt0117008 Matilda, tt0359950 The Secret Life of Walter Mitty, tt1135503 Julie & Julia,
        tt1412386 The Best Exotic Marigold Hotel, tt4698684 Hunt for the Wilderpeople, tt2278388 The Grand Budapest Hotel, tt1083452 Eddie the Eagle,
        tt8079248 Yesterday, tt0250494 Legally Blonde, tt0112697 Clueless, tt0458352 The Devil Wears Prada, tt0461770 Enchanted, tt0427327 Hairspray,
        tt0119217 Good Will Hunting, tt0097165 Dead Poets Society, tt4364194 The Peanut Butter Falcon, tt10366460 CODA, tt6966692 Green Book,
        tt1049413 Up, tt0382932 Ratatouille, tt0114709 Toy Story, tt2194499 About Time, tt5151570 Mrs. Harris Goes to Paris, tt0118826 The Castle,
        tt0085859 Local Hero, tt0105488 Strictly Ballroom, tt1485796 The Greatest Showman, tt6166392 Wonka, tt1389137 We Bought a Zoo
    """)

    val GHIBLI = ids("""
        tt0087544 Nausicaä of the Valley of the Wind, tt0092067 Castle in the Sky, tt0095327 Grave of the Fireflies, tt0096283 My Neighbor Totoro,
        tt0097814 Kiki's Delivery Service, tt0102587 Only Yesterday, tt0104652 Porco Rosso, tt0108432 Ocean Waves, tt0110008 Pom Poko,
        tt0113824 Whisper of the Heart, tt0119698 Princess Mononoke, tt0206013 My Neighbors the Yamadas, tt0245429 Spirited Away,
        tt0347618 The Cat Returns, tt0347149 Howl's Moving Castle, tt0495596 Tales from Earthsea, tt0876563 Ponyo,
        tt1568921 The Secret World of Arrietty, tt1798188 From Up on Poppy Hill, tt2013293 The Wind Rises, tt2576852 The Tale of the Princess Kaguya,
        tt3398268 When Marnie Was There, tt3666024 The Red Turtle, tt12441478 Earwig and the Witch, tt6587046 The Boy and the Heron
    """)

    private fun ids(s: String) = Regex("""\btt\d+""").findAll(s).map { it.value }.toList()
}
