---- MODULE SameFirstWord ----
\* compiler: -Dstla.compile.infer=false
\* many states
\* 480,000 states whose rows have several words, and only a few different first words. The numbers are spread like random ones, so some states have the same half of a hash and the same first word. They are different states.
EXTENDS Integers
VARIABLES a, b, c, d
Two == {0, 2147483646}
Spread(n, p) == {((k * 104729) % 9973) * 215000 + ((k * 7919) % 211) + p : k \in 0..n}
Init == a \in Two /\ b \in Two /\ c \in Spread(599, 11) /\ d \in Spread(199, 1234)
Next == FALSE /\ UNCHANGED <<a, b, c, d>>
====
