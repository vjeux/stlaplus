---- MODULE AnotherStoreAfterAFullOne ----
\* compiler: -Xmx45m -Dstla.compile.after=3
\* many states
\* not through the disk
\* When there is no memory for more states, the store ends, and another one can begin with the states that wait. Whether these leave enough room was asked with the limit that only holds while there is no store. So the answer was no far too often, and TLC did all the rest, for which 45 MB aren't enough here:
\* "Java ran out of memory". With 48 MB the result was right, but it took four times as long. Since the repair it is right from 41 MB on. Below that the store can't begin again and TLC goes on alone, with 36 MB and with some sizes between 39 and 40 until there is no memory left.
EXTENDS Integers, TLC
CONSTANTS a, b
VARIABLES c, w
P == {a, b}
Same == Permutations(P)
F(f) == [p \in P |-> [i \in 1..24 |-> 100000000 * f[p][1 + (i % 3)] + 37 * f[p][1 + ((i + 1) % 3)] + i]]
Init == c = [p \in P |-> [i \in 1..3 |-> 0]] /\ w = F(c)
Next == \E p \in P, i \in 1..3 : c[p][i] < 7 /\ c' = [c EXCEPT ![p][i] = @ + 1] /\ w' = F(c')
Inv == c[a][1] < 99
====
