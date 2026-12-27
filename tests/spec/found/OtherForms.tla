---- MODULE OtherForms ----
\* compiler: -Dstla.compile.infer=false -Dstla.compile.machine=2
\* The values {1, 2} and 1..2 are equal, but TLC prints them in different ways. The rows only have the number of a function with such a value, and beside it the number of its form, which is not compared.
\* The first state of the counterexample shows whether the second number is there, too.
EXTENDS Integers
VARIABLES t, s
Init == t \in 0..9 /\ (IF t < 5 THEN s = [x \in {1, t} |-> 0] ELSE IF t < 7 THEN s = [x \in {4} |-> {1, 2}] ELSE s = [x \in {4} |-> 1..2])
Next == t < 10 /\ t' = t + 10 /\ s' = s
Inv == t # 18
====
