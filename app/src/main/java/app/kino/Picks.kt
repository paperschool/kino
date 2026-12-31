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

    private fun ids(s: String) = Regex("""\btt\d+""").findAll(s).map { it.value }.toList()
}
