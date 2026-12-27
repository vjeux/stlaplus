---- MODULE SetsOfPairs ----
(* Sets that are only known as values, because their members have too many forms: \cup, \cap and \ of two of them, one member more or less, and UNION. Some have more than 16 members, and there a member is looked for by halves. h counts what comes out, so a mistake in any of them is another state. *)
EXTENDS Integers, FiniteSets, Sequences
VARIABLES s, t, n, h
P(k) == <<k % 23, (k * k) % 31, {k % 5, k % 7}>>
Init == s = {} /\ t = {} /\ n = 0 /\ h = <<>>
Next == /\ n < 700 /\ n' = n + 1
        /\ s' = (IF n % 60 = 59 THEN {P(n)} ELSE (s \cup {P(n)}) \ {P(n - 40)})
        /\ t' = (IF n % 50 = 49 THEN {} ELSE t \cup {P(2 * n), P(n + 3)})
        /\ h' = <<Cardinality(s \cup t), Cardinality(s \cap t), Cardinality(s \ t), Cardinality(t \ {P(n)}), Cardinality(UNION {p[3] : p \in s}), P(n + 1) \in t, s \cup {P(n - 1)} = s, Cardinality(UNION {s, t, {P(n)}})>>
Inv == s \subseteq (s \cup t) /\ (s \ t) \cup (s \cap t) = s /\ (t \cup s) = (s \cup t)
====
