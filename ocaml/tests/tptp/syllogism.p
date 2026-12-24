% Comments, both kinds, and all connectives that Zenon knows.
/* This one goes
   over two lines. */
fof(all_men_are_mortal, axiom, ! [X] : (man(X) => mortal(X))).
fof(socrates_is_a_man, axiom, man(socrates)).
fof(goal, conjecture, mortal(socrates)).
