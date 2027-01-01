---- MODULE AnswersThatFailOrAreNotListed ----
\* Errors, functions that aren't worked out, the depth of the stack, and arguments that nobody asks for.
EXTENDS Integers, Sequences, TLC, FiniteSets
VARIABLES n, out
Lazy(z) == [i \in 1..3 |-> 10 \div (i - z)]
Ap(z, i) == Lazy(z)[i]
Un(z, y) == IF z > 1 THEN z ELSE y
Fcn(z) == [i \in Nat |-> i + z]
Fil(z) == {i \in 1..6 : i % 3 = z}
Sub(z) == SUBSET (1..z)
Cup(z) == {z, 1} \cup {5, 3}
Txt(z) == ToString([i \in {2, 1} |-> z])
Lam(F(_), z) == F(z) + F(z)
Rec(z) == [c |-> {z, 1}, b |-> 1..z, a |-> <<z, z>>]
Init == n = 0 /\ out = <<>>
Next == /\ n < 14 /\ n' = n + 1
        /\ out' = <<Ap(2, 1), Ap(2, 3), Ap(2, 1), Un(2, 1 \div (n - n)), Un(2, 7), Un(2, 1 \div (n - n)), Fcn(n % 2)[4], Fcn(n % 2)[5], ToString(Fil(n % 3)), ToString(Fil(n % 3)), ToString(Sub(n % 3)), ToString(Sub(n % 3)), ToString(Cup(n % 2)), ToString(Cup(n % 2)), Cup(n % 2) = {1}, ToString(Cup(n % 2)), Txt(n % 2), Txt(n % 2),
              Lam(LAMBDA y : y + n, n % 2), Lam(LAMBDA y : y + n, n % 2), Lam(LAMBDA y : y * 2, n % 2), ToString(Rec(n % 3)), Rec(n % 3) = Rec(n % 3), ToString(Rec(n % 3)), Rec(n % 3)>>
====
