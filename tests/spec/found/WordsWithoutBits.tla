---- MODULE WordsWithoutBits ----
\* compiler: -Dstla.compile.infer=false
\* The numbers of three variables fill a word of the row up to the last bit. The fourth variable had only one value in the first thousand states, so there is no bit for it. All states with its other value need another layout.
EXTENDS Integers
VARIABLES a, b, c, d
A == {0, 2097151}
B == {2097151} \cup {k * 1000 : k \in 0..9}
C == {4194303} \cup {k * 1000 : k \in 0..59}
Init == d \in {0, 1} /\ a \in A /\ b \in B /\ c \in C
Next == FALSE /\ UNCHANGED <<a, b, c, d>>
====
