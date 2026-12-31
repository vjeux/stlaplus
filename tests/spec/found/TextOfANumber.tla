---- MODULE TextOfANumber ----
(* `ToString` of a number, a boolean, a string or a model value always gives the same text, so the code can take it, but only if TLC has that string already: TLC has strings in the order in which they were made, and CHOOSE and the order of a set show that. Here the strings come up during the search, larger numbers first, and "7" stands in the
   specification. For everything else the text can show how it was written, as for a record, and TLC does it. The code has the fields of a record sorted, and the text of a sorted one is there, too: it stands in Known. *)
EXTENDS Integers, Sequences, TLC
CONSTANTS m1, m2, T_a
VARIABLES n, s, all
\* TLC sorts fields by where their names stand first in the text.
Order == [a |-> 0, b |-> 0]
Known == {"[a |-> TRUE, b |-> 8]", "[a |-> TRUE, b |-> 3]"}
Name(k) == "n-" \o ToString(k)
Init == n = 9 /\ s = "7" /\ all = {}
Down == n > 0 /\ n' = n - 1 /\ s' = ToString(n) /\ all' = all \cup {Name(n)}
Same == n < 7 /\ n' = n /\ s' = ToString(ToString(n) = s) /\ all' = {ToString(n), Name(n), ToString(m1), ToString(m2), ToString(T_a), ToString("a")}
First == n < 5 /\ n' = n - 1 /\ n > 0 /\ s' = (CHOOSE x \in all \cup {ToString(n)} : TRUE) /\ all' = {}
Set == n = 3 /\ n' = 2 /\ s' = ToString({n, 1}) /\ all' = {ToString(<<n, "x">>), ToString([b |-> n, a |-> TRUE])}
\* Nobody knows before what kind of value it is: only one of these texts is always the same.
Some == n \in {4, 8} /\ n' = n - 2 /\ s' = ToString(IF n = 8 THEN [b |-> n, a |-> TRUE] ELSE n) /\ all' = {}
\* The text of 31 is there before the search begins for whoever works out constants first, and that would be too early: "3" comes first.
Late == n = 2 /\ n' = 1 /\ s' = (CHOOSE x \in {ToString(31), ToString(n + 1)} : TRUE) /\ all' = {}
Next == Down \/ Same \/ First \/ Set \/ Some \/ Late
Fine == Len(s) < 24 /\ s \notin Known /\ (s = ToString(n) => ToString(s) = "\"" \o s \o "\"")
====
