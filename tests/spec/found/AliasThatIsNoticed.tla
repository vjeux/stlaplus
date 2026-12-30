---- MODULE AliasThatIsNoticed ----
\* The body of g stores and asks for the level, but only the alias and the postcondition work it out: TLC does that itself, once the search is over. So there is code for this specification all the same (`Held`).
EXTENDS Integers, TLC
VARIABLES n, x
g == [i \in Nat |-> IF TLCSet(1, TLCGet(1) + 1) THEN TLCGet("level") + TLCGet(1) + i ELSE 0]
Init == n = 0 /\ x = 0 /\ TLCSet(1, 0)
Next == n < 700 /\ n' = n + 1 /\ x' = (x + n) % 11
Spec == Init /\ [][Next]_<<n, x>>
Al == [n |-> n, q |-> g[1], x |-> x]
Po == PrintT(<<"post", g[2], TLCGet(1)>>)
Inv == n # 600
====
