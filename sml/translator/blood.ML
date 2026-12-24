(*  Title:      blood.ML

Expressions and statements of Blood, and their layout.
*)

structure Blood =
struct

datatype bx =
  T of string
| Call of string * bx list * bool                 (*function, arguments, whether it can fail*)
| Meth of bx * string * bx list
| Op of string * bx * bx
| Not of bx
| If of bx * bs list * bs list
| Try of bs list * bs list                        (*the exception is Ex { v }*)
| Arr of bx list
| Raise of bx
| With of string * bx * bx                        (*a name for a value, inside of an expression*)
and bs =
  Let of string * bx * int                        (*source line, 0 if it has none*)
| Set of string * bx
| Do of bx * int
| Val of bx
| Ret of bx
| Return
| Continue
| Break
| Loop of bs list;

val width = 120;


(* on one line *)

exception Tall;

fun flat e =
  (case e of
    T s => s
  | Call (f, es, fails) => f ^ "(" ^ commas (map flat es) ^ ")" ^ (if fails then "?" else "")
  | Meth (x, m, es) => flat_arg x ^ "." ^ m ^ "(" ^ commas (map flat es) ^ ")"
  | Op (p, a, b) => flat_op p a ^ " " ^ p ^ " " ^ flat_op p b
  | Not (T s) => "!" ^ s
  | Not (e as Call _) => "!" ^ flat e
  | Not (e as Meth _) => "!" ^ flat e
  | Not e => "!(" ^ flat e ^ ")"
  | If (c, a, b) => "if " ^ flat c ^ " { " ^ flat_block a ^ " } else { " ^ flat_block b ^ " }"
  | Try _ => raise Tall
  | Arr es => "[" ^ commas (map flat es) ^ "]"
  | Raise e => "fail " ^ flat e
  | With (n, a, b) => "{ let " ^ n ^ " = " ^ flat a ^ "; " ^ flat b ^ " }")
and flat_arg e = (case e of Op _ => "(" ^ flat e ^ ")" | Not _ => "(" ^ flat e ^ ")" | If _ => "(" ^ flat e ^ ")" | _ => flat e)
and flat_op p e =
  (case e of
    Op (q, _, _) => if q = p andalso (p = "&&" orelse p = "||") then flat e else "(" ^ flat e ^ ")"
  | If _ => "(" ^ flat e ^ ")"
  | _ => flat e)
and flat_block b =
  (case b of
    [Val (If _)] => raise Tall
  | [Val e] => flat e
  | [Ret e] => "return " ^ flat e
  | [Do (e as Raise _, _)] => flat e
  | _ => raise Tall);


(* on several lines *)

val comments = Unsynchronized.ref ([]: (int * string list) list);  (*those of the source that were not printed yet*)

fun spaces n = String.implode (replicate n #" ");

fun comment_lines ind line =
  if line = 0 then []
  else
    (case ! comments of
      (l, ls) :: rest => if l < line then (comments := rest; map (fn s => spaces ind ^ s) ls @ comment_lines ind line) else []
    | [] => []);

fun lines ind pre e suf =
  (case (SOME (flat e) handle Tall => NONE) of
    SOME s =>
      if ind + size pre + size s + size suf <= width then [spaces ind ^ pre ^ s ^ suf]
      else tall ind pre e suf
  | NONE => tall ind pre e suf)

and tall ind pre e suf =
  (case e of
    T s => [spaces ind ^ pre ^ s ^ suf]
  | Call (f, es, fails) =>
      spaces ind ^ pre ^ f ^ "(" ::
      maps (fn (i, a) => lines (ind + 4) "" a (if i = length es - 1 then "" else ",")) (map_index I es) @
      [spaces ind ^ ")" ^ (if fails then "?" else "") ^ suf]
  | Meth (x, m, es) =>
      if exists (fn T _ => false | _ => true) es then
        (case x of
          T s =>
            spaces ind ^ pre ^ s ^ "." ^ m ^ "(" ::
            maps (fn (i, a) => lines (ind + 4) "" a (if i = length es - 1 then "" else ",")) (map_index I es) @
            [spaces ind ^ ")" ^ suf]
        | _ => lines ind pre x ("." ^ m ^ "(" ^ commas (map flat es) ^ ")" ^ suf))
      else lines ind pre x ("." ^ m ^ "(" ^ commas (map flat es) ^ ")" ^ suf)
  | Op (p, a, b) =>
      let
        fun operands (e as Op (q, x, y)) = if q = p andalso (p = "&&" orelse p = "||") then operands x @ operands y else [e]
          | operands e = [e];
        val es = (case operands e of [_] => [a, b] | es => es);
        fun paren e = (case e of Op _ => ("(", ")") | If _ => ("(", ")") | _ => ("", ""));
      in
        maps (fn (i, x) =>
          let
            val (l, r) = paren x;
            val pre' = if i = 0 then pre ^ l else p ^ " " ^ l;
            val suf' = if i = length es - 1 then r ^ suf else r;
          in lines (if i = 0 then ind else ind + 4) pre' x suf' end) (map_index I es)
      end
  | Not e => lines ind (pre ^ "!(") e (")" ^ suf)
  | If (c, a, b) => lines ind (pre ^ "if ") c " {" @ block (ind + 4) a @ else_part ind b suf
  | Try (a, b) =>
      spaces ind ^ pre ^ "try {" :: block (ind + 4) a @ [spaces ind ^ "} catch { Ex { v } => {"] @ block (ind + 4) b @
      [spaces ind ^ "} }" ^ suf]
  | Arr es =>
      spaces ind ^ pre ^ "[" ::
      maps (fn (i, a) => lines (ind + 4) "" a (if i = length es - 1 then "" else ",")) (map_index I es) @
      [spaces ind ^ "]" ^ suf]
  | Raise e => lines ind (pre ^ "fail ") e suf
  | With (n, a, b) => spaces ind ^ pre ^ "{" :: lines (ind + 4) ("let " ^ n ^ " = ") a "" @ lines (ind + 4) "" b "" @ [spaces ind ^ "}" ^ suf])

and else_part ind b suf =
  (case b of
    [] => [spaces ind ^ "}" ^ suf]
  | [Val (If (c, a, b'))] => else_if ind c a b' suf
  | [Do (If (c, a, b'), _)] => else_if ind c a b' suf
  | _ => spaces ind ^ "} else {" :: block (ind + 4) b @ [spaces ind ^ "}" ^ suf])

and else_if ind c a b suf = lines ind "} else if " c " {" @ block (ind + 4) a @ else_part ind b suf

and block ind b = maps (statement ind) b

and statement ind s =
  (case s of
    Let (n, e, l) => comment_lines ind l @ lines ind ("let " ^ n ^ " = ") e ""
  | Set (n, e) => lines ind (n ^ " = ") e ""
  | Do (e, l) => comment_lines ind l @ lines ind "" e ""
  | Val e => lines ind "" e ""
  | Ret e => lines ind "return " e ""
  | Return => [spaces ind ^ "return ()"]
  | Continue => [spaces ind ^ "continue"]
  | Break => [spaces ind ^ "break"]
  | Loop b => [spaces ind ^ "loop {"] @ block (ind + 4) b @ [spaces ind ^ "}"]);

end;
