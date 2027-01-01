---- MODULE LevelsOfWhatAnInstancePutsB ----
EXTENDS Naturals
VARIABLE x
I == INSTANCE LevelsOfWhatAnInstancePutsA WITH D <- x' = x + 1
====
