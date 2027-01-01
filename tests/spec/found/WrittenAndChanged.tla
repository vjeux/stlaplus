---- MODULE WrittenAndChanged ----
\* EXCEPT of a record that nobody has sorted yet gives one with its fields in the same order, for one field, for one behind another one, and for a field that isn't there. Of a sorted one it gives a sorted one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
R(i) == [cc |-> i, aa |-> i + 1, bb |-> [bb |-> i, aa |-> 2]]
Init == First.aa = 0 /\ n = 0 /\ out = <<>>
Next == /\ n < 4 /\ n' = n + 1
        /\ LET r == R(n) a == [r EXCEPT !.cc = @ + 1] b == [r EXCEPT !.bb.aa = n] c == [r EXCEPT !.bb.aa = n, !.aa = 7, !.cc = @ + n] d == [r EXCEPT !.zz = 1]
               before == <<ToString(a), ToString(b), ToString(c), ToString(d), ToString(r)>> sorts == r = R(n + 1) /\ b = b
           IN out' = <<before, sorts, ToString([r EXCEPT !.cc = 5]), ToString([r EXCEPT !.bb.aa = 5]), ToString(r), [r EXCEPT !.bb.aa = 5].cc>>
====
