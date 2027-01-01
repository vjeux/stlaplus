---- MODULE WrittenKeptWithItsOrder ----
\* D is asked for records with the same names and values that are written in three orders, and gives a text or a record. Each answer has its own order.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
D(p) == LET k == ToString(p) IN IF k = "" THEN "none" ELSE k
G(p) == IF p.aa >= 0 /\ p.bb >= 0 /\ p.cc >= 0 THEN [cc |-> p.aa, aa |-> p.bb, bb |-> p.cc] ELSE p
A(i) == <<[aa |-> i, bb |-> i, cc |-> i], [cc |-> i, bb |-> i, aa |-> i], [bb |-> i, aa |-> i, cc |-> i]>>
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 8 /\ n' = n + 1
        /\ \E x \in {A(1)} : \E a \in {x[1]} : \E b \in {x[2]} : \E c \in {x[3]} : \E p \in {D(a)} : \E q \in {D(b)} : \E r \in {D(c)} : \E g \in {G(a)} : \E h \in {G(b)} :
           out' = <<p, q, r, D(<<a, b>>), D(<<b, a>>), D(<<c, c>>), ToString(g), ToString(h), IF n > 4 THEN g = h ELSE n, ToString(g), ToString(h), D(g), D(h)>>
====
