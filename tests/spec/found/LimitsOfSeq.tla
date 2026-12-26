---- MODULE LimitsOfSeq ----
(* An invariant x \in Seq(S) says what the elements of a sequence can be, however it is written. It says that for a to d, but not for e. So the analysis gives a to d a form of their own: it can't know that n * n is never 3 modulo 7, and an "x" never comes.
   A function on 1..3 is a member of Seq(S), too: f stays a function, and the invariant must not leave nothing of it. *)
EXTENDS Integers, Sequences
VARIABLES n, a, b, c, d, e, f
\* form of a: sequence of 3 x 0..5
\* form of b: sequence of 3 x 0..5
\* form of c: sequence of 3 x 0..5
\* form of d: sequence of 3 x 0..5
\* form of e: any
\* form of f: (3 x 0..4)
All == Seq(1..5)
P(s) == Seq(s)
Init == n = 0 /\ a = <<>> /\ b = <<>> /\ c = <<>> /\ d = <<>> /\ e = <<>> /\ f = [i \in 1..3 |-> 0]
Step(q) == IF Len(q) > 2 THEN Tail(q) ELSE Append(q, IF (n * n) % 7 = 3 THEN "x" ELSE (n % 5) + 1)
Next == n < 60 /\ n' = n + 1 /\ a' = Step(a) /\ b' = Step(b) /\ c' = Step(c) /\ d' = Step(d) /\ e' = Step(e) /\ f' = [f EXCEPT ![(n % 3) + 1] = n % 5]
Inv == a \in Seq(1..5) /\ b \in All /\ c \in P(1..5) /\ (LET s == Seq(1..5) IN d \in s) /\ f \in Seq(0..4)
====
