---- MODULE WrittenAsText ----
\* What is printed of a record that nobody has sorted yet has its fields in the order of the text, and in TLC's order afterwards. So has its DOMAIN.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, aa |-> i + 1, bb |-> [bb |-> i, aa |-> 2]]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 4 /\ n' = n + 1
        /\ LET r == R(n) s == ToString(r) d == ToString(DOMAIN r) e == r = [aa |-> n + 1, bb |-> [aa |-> 2, bb |-> n], cc |-> n] IN out' = <<s, d, e, ToString(r), ToString(DOMAIN r), r.cc, r.bb.aa>>
====
