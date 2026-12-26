---- MODULE RowLimits ----
(* A sequence, or a set of sets, has a form of its own if all of it takes at most 256 bits, how many there are included, and each part at most 64. Else its value has a number. Each variable here is just inside or just outside of that: 7 + 124 * 2 = 255 bits
   for a and 7 + 125 * 2 for b, 5 + 31 * 8 = 253 for c and 6 + 32 * 8 for d, 2 + 3 * 64 = 194 for e, 65 bits for each element of f, and 5 + 31 * 8 = 253
   for g: its numbers come from k, which has no end that is known, and these count as 8 bits, as in blood-tla. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, a, b, c, d, e, f, g, k
\* form of a: sequence of 124 x 0..3
\* form of b: any
\* form of c: at most 31 x bits 8
\* form of d: any
\* form of e: sequence of 3 x bits 64
\* form of f: any
\* form of g: sequence of 31 x 0..255
\* form of k: 0..255
Some(i) == {(i % 8) + 1, ((i * 3) % 7) + 1, ((i * 5) % 8) + 1, ((i \div 8) % 8) + 1}
Init == n = 0 /\ a = <<>> /\ b = <<>> /\ c = {} /\ d = {} /\ e = <<>> /\ f = <<>> /\ g = <<>> /\ k = 0
Next == /\ n < 400 /\ n' = n + 1
        /\ a' = (IF Len(a) < 124 THEN Append(a, (n * 7) % 4) ELSE Tail(a))
        /\ b' = (IF Len(b) < 125 THEN Append(b, (n * 7) % 4) ELSE Tail(b))
        /\ c' = (IF Cardinality(c) < 31 THEN c \cup {Some(n)} ELSE c \ {Some(n - 40)})
        /\ d' = (IF Cardinality(d) < 32 THEN d \cup {Some(n)} ELSE d \ {Some(n - 40)})
        /\ e' = (IF Len(e) < 3 THEN Append(e, {i \in 1..64 : i % ((n % 5) + 2) = 0}) ELSE Tail(e))
        /\ f' = (IF Len(f) < 3 THEN Append(f, {i \in 1..65 : i % ((n % 5) + 2) = 0}) ELSE Tail(f))
        /\ g' = (IF Len(g) < 31 THEN Append(g, k) ELSE Tail(g)) /\ k' = (IF n % 50 = 49 THEN 0 ELSE k + 1)
Inv == Len(a) < 125 /\ Len(b) < 126 /\ Cardinality(c) < 32 /\ Cardinality(d) < 33 /\ Len(g) < 32
====
