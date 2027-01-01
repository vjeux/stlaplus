---- MODULE AnswersThatShareTheirParts ----
\* A definition lists or sorts a value that its answer or somebody else has, too: a constant, a part of its argument, or a function that TLC keeps as it was written.
EXTENDS Integers, Sequences, TLC, FiniteSets
VARIABLES n, out, r, q
C == {3, 1, 2}
W == [i \in {2, 1} |-> i]
Set(p) == p.s
Same(p, z) == p.s = {1, 2, 3} /\ z > 0
Two(p) == IF p.a > 0 THEN p ELSE [p EXCEPT !.a = 5]
Eq(p, z) == p = [b |-> 1, a |-> z]
New(z, y) == [b |-> z, a |-> y, c |-> (z + y)]
Con(z) == IF z > 1 /\ C = {1, 2, 3} THEN z ELSE z + 1
Fun(z) == IF z > 1 /\ W = <<1, 2>> THEN z ELSE z + 1
Pick(p) == CHOOSE e \in p.t : e > 1
Init == n = 0 /\ out = <<>> /\ r = [b |-> 1, a |-> 0] /\ q = <<>>
Next == /\ n < 12 /\ n' = n + 1
        /\ r' = [b |-> 1, a |-> (n % 3)]
        /\ LET w == [b |-> 1, a |-> (n % 3)]
               u == [s |-> {3, 1, 2}, a |-> (n % 2)]
               k == New(n % 3, 2)
               l == New(n % 3, 2) IN
           /\ out' = <<ToString(w), Eq(w, n % 3), ToString(w), ToString(u), Same(u, n % 2), ToString(u), Same(u, n % 2), Con(n % 3), Con(n % 3), Fun(n % 3), ToString(k), k = [a |-> 2, b |-> (n % 3), c |-> (n % 3) + 2], ToString(k), ToString(l), ToString(New(n % 3, 2))>>
           /\ q' = <<Two(w), Set(u), Pick([t |-> {3, 2, 1}, x |-> (n % 2)]), ToString(C), Eq(r, n % 3), Eq(r, n % 3)>>
====
