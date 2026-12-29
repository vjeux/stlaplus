---- MODULE ConstAhead ----
\* RECURSIVE puts Down in front of Base, so TLC works out Down while Base has no value yet, and Side is made for that. When First uses Side, Base has its value, and nothing is worked out again.
EXTENDS Integers, TLC
VARIABLES v, out
RECURSIVE Down
RECURSIVE Side(_)
Base == Print("base", 3)
Draw == RandomElement(1..1000)
Side(a) == IF a > 100 THEN 0 ELSE a + Base + Draw - Draw
Down == Side(1) + Side(2)
First == Side(3)
Second == Side(4) + Side(5)
Init == v = 0 /\ out = <<>>
Next == v < 3 /\ v' = v + 1 /\ out' = <<Down, First, Second, Side(v)>>
====
