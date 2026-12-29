---- MODULE ModulesInAModule ----
\* Three modules inside of each other. The inner ones use names of those around them, and instances of them put something else in place of their own.
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANT N
VARIABLES x, up
Out(q) == IF q > 90 THEN 0 ELSE q + N + x
Say(n, e) == Print(<<n, e>>, e)
---- MODULE Mid ----
VARIABLE w
Help(q) == IF q > 90 THEN {} ELSE {i \in 0..q : i # w /\ i < N + x}
---- MODULE Low ----
VARIABLE z
Lowest(q) == IF q > 90 THEN {} ELSE Help(q) \cup {z, Out(q), w}
Primed(q) == z' > q
====
K(p) == INSTANCE Low WITH z <- p + w
Go(q) == IF q > 90 THEN {} ELSE K(q)!Lowest(q) \cup Help(q + 1)
More(q) == <<Go(q), Help(q), K(w)!Lowest(1), Say("more", q)>>
====
J == INSTANCE Mid WITH w <- x + 1
J2(p) == INSTANCE Mid WITH w <- Say("p", p)
Init == x = 0 /\ up = <<>>
Next == x < 3 /\ x' = x + 1 /\ up' = <<J!More(x), J2(x)!More(1), J2(2)!Go(x), J!K(3)!Lowest(x), J2(x)!Help(2)>>
Inv == \A q \in 0..1 : J!Go(q) # {90} /\ J2(q)!Help(q) # {91}
====
