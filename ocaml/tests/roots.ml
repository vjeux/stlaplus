(* Checks a rule that the Blood files have to follow because the collector moves blocks.

   A function that may collect gets the first free place on the stack of roots, [sp + m]. During such a call the blocks that
   the places below refer to stay where they are, and all others may move. So a value that is used after the call, or that
   waits in a register while another argument is computed, has to be in a place below [sp + m] at that time.

   This reads the Blood files themselves and knows nothing of what the translator thought. It follows each function in the
   order in which Blood runs it and complains about every use of a value that a collection may have left behind.

     roots.exe FILE.blood...

   Values that are no blocks do not count; the signatures of the functions in all files say which results are values. Many
   functions allocate only when they are about to fail. So this first finds out which ones can collect and still return. *)

(* ---------------------------------------------------------------- words *)

type token = { t : string; kind : char;  (** i(dentifier) n(umber) s(tring) p(unctuation) e(nd) *) line : int; first : bool;  (** first on its line *) close : bool  (** nothing before it *) }

let starts s p = String.length s >= String.length p && String.sub s 0 (String.length p) = p
let read_file f = In_channel.with_open_bin f In_channel.input_all

let tokens file =
  let s = read_file file in
  let n = String.length s in
  let out = ref [] and line = ref 1 and first = ref true in
  let add kind i j = out := { t = String.sub s i (j - i); kind; line = !line; first = !first; close = i > 0 && s.[i - 1] <> ' ' && s.[i - 1] <> '\n' } :: !out; first := false in
  let word c = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c = '_' in
  let rec string i =
    (* the end of a string that starts before i; an expression in it may have strings of its own *)
    if s.[i] = '"' then i + 1
    else if s.[i] = '\\' then string (i + 2)
    else if s.[i] = '$' && s.[i + 1] = '{' then string (braces (i + 2))
    else (if s.[i] = '\n' then incr line; string (i + 1))
  and braces i = if s.[i] = '}' then i + 1 else if s.[i] = '{' then braces (braces (i + 1)) else if s.[i] = '"' then braces (string (i + 1)) else braces (i + 1) in
  let rec go i =
    if i < n then
      match s.[i] with
      | '\n' -> incr line; first := true; go (i + 1)
      | ' ' | '\t' | '\r' -> go (i + 1)
      | '/' when i + 1 < n && s.[i + 1] = '/' -> go (match String.index_from_opt s i '\n' with Some j -> j | None -> n)
      | '"' -> let j = string (i + 1) in add 's' i j; go j
      | '\'' -> let j = if s.[i + 1] = '\\' then String.index_from s (i + 3) '\'' else String.index_from s (i + 2) '\'' in add 'n' i (j + 1); go (j + 1)
      | 'b' when i + 1 < n && s.[i + 1] = '"' -> let j = string (i + 2) in add 's' i j; go j
      | '0' .. '9' ->
          let rec num j =
            if j < n && (word s.[j] || (s.[j] = '.' && j + 1 < n && s.[j + 1] >= '0' && s.[j + 1] <= '9') || ((s.[j] = '-' || s.[j] = '+') && (s.[j - 1] = 'e' || s.[j - 1] = 'E') && not (String.length s > i + 1 && s.[i + 1] = 'x'))) then num (j + 1)
            else j
          in
          let j = num i in
          add 'n' i j; go j
      | c when word c -> let rec id j = if j < n && word s.[j] then id (j + 1) else j in let j = id i in add 'i' i j; go j
      | _ ->
          let two = if i + 1 < n then String.sub s i 2 else "" in
          let three = if i + 2 < n then String.sub s i 3 else "" in
          let k = if three = "..=" then 3 else if List.mem two [ "=="; "!="; "<="; ">="; "&&"; "||"; "->"; "=>"; ".."; "<<"; ">>"; "+="; "-="; "*="; "|="; "&=" ] then 2 else 1 in
          add 'p' i (i + k); go (i + k)
  in
  go 0;
  add 'e' n n;
  Array.of_list (List.rev !out)

(* ---------------------------------------------------------------- expressions *)

type exp = { e : desc; at : int  (** line *) }

and desc =
  | Name of string  (** also a path with dots, if it does not start with a variable *)
  | Const of string
  | Call of string * exp list  (** a function by its path *)
  | Method of exp * string * exp list
  | Field of exp * string
  | Index of exp * exp
  | Group of exp list  (** an array or a structure: has what these have *)
  | Both of exp list  (** an operator: a number comes out *)
  | Sum of exp * exp  (** an address stays one when a number is added *)
  | Value of exp  (** [V { v: e }] *)
  | If of exp * exp * exp option
  | Match of exp * (string list * exp) list
  | Loop of (string * exp) list * exp  (** ends with [Break] or [Return] *)
  | While of exp * exp
  | For of string * exp * exp
  | Continue of exp list
  | Break
  | Return of exp option
  | Fail of exp
  | Try of exp * (string list * exp) list
  | Block of exp list
  | Let of string * string * exp  (** name, type if it is written *)
  | Assign of string * exp

type fn = { name : string; params : (string * string) list; result : string; body : exp; file : string }

exception Syntax of string

(** Reads the functions in a file. *)
let parse file =
  let a = tokens file in
  let p = ref 0 in
  let cur () = a.(!p) in
  let peek k = a.(min (!p + k) (Array.length a - 1)) in
  let next () = let t = a.(!p) in (if t.kind = 'e' then raise (Syntax (file ^ ": the end is missing"))); incr p; t in
  let bad what = raise (Syntax (Printf.sprintf "%s:%d: %s at %s" file (cur ()).line what (cur ()).t)) in
  let is s = (cur ()).t = s && (cur ()).kind <> 's' in
  let expect s = if is s then incr p else bad ("expected " ^ s) in
  let mk at e = { e; at } in
  (* Goes over a type or whatever else stands before one of these words, with everything in brackets. *)
  let skip_to stop =
    let b = Buffer.create 10 in
    let rec go depth =
      let t = cur () in
      if t.kind = 'e' || (depth = 0 && List.mem t.t stop) then ()
      else begin
        Buffer.add_string b t.t;
        incr p;
        go (match t.t with "(" | "[" | "{" | "<" -> depth + 1 | ")" | "]" | "}" | ">" -> depth - 1 | ">>" -> depth - 2 | _ -> depth)
      end
    in
    go 0;
    Buffer.contents b
  in
  let level = function
    | "||" -> 1 | "&&" -> 2 | "==" | "!=" -> 3 | "<" | "<=" | ">" | ">=" -> 4 | ".." | "..=" -> 5 | "|" -> 6 | "^" -> 7 | "&" -> 8 | "<<" | ">>" -> 9 | "+" | "-" -> 10
    | "*" | "/" | "%" -> 11 | _ -> 0
  in
  let upper s = s <> "" && s.[0] >= 'A' && s.[0] <= 'Z' in
  (* [free]: inside brackets, where the end of a line means nothing. [plain]: before the brace of a block, where a name and a
     brace are no structure. *)
  let rec exp ~free ~plain l =
    let x = ref (unary ~free ~plain) in
    let rec go () =
      let t = cur () in
      let k = if t.kind = 'p' then level t.t else 0 in
      if k >= l && (free || not t.first) then begin
        incr p;
        let y = if (t.t = ".." || t.t = "..=") && (is "]" || is "{") then mk t.line (Const "") else exp ~free ~plain (k + 1) in
        x := mk t.line (match t.t with "+" | "-" -> Sum (!x, y) | "&&" | "||" -> If (!x, y, None) | _ -> Both [ !x; y ]);
        go ()
      end
    in
    go ();
    !x
  and unary ~free ~plain =
    let t = cur () in
    match t.t with
    | ("-" | "!" | "~") when t.kind = 'p' -> incr p; mk t.line (Both [ unary ~free ~plain ])
    | ".." when t.kind = 'p' -> incr p; if is "]" then mk t.line (Const "") else unary ~free ~plain
    | ("mut" | "move") when t.kind = 'i' -> incr p; unary ~free ~plain
    | _ -> postfix ~free ~plain (primary ~free ~plain)
  and args close =
    let rec go l = if is close then (incr p; List.rev l) else let x = exp ~free:true ~plain:false 1 in (if is "," then incr p); go (x :: l) in
    go []
  and postfix ~free ~plain x =
    let t = cur () in
    if t.first && not free then x
    else
      match t.t with
      | "." when t.kind = 'p' ->
          incr p;
          let n = next () in
          if is "(" then (incr p; postfix ~free ~plain (mk t.line (let l = args ")" in match path x with Some q when n.t <> "keep" || List.length l <> 2 -> Call (q ^ "." ^ n.t, l) | _ -> Method (x, n.t, l))))
          else postfix ~free ~plain (mk t.line (match path x with Some q -> Name (q ^ "." ^ n.t) | None -> Field (x, n.t)))
      | "(" when t.kind = 'p' -> incr p; let l = args ")" in postfix ~free ~plain (mk t.line (match x.e with Name q -> Call (q, l) | _ -> bad "call"))
      | "[" when t.kind = 'p' -> incr p; let i = exp ~free:true ~plain:false 1 in expect "]"; postfix ~free ~plain (mk t.line (Index (x, i)))
      | "?" when t.kind = 'p' -> incr p; postfix ~free ~plain x
      | "is" when t.kind = 'i' -> incr p; (if is "." then incr p); ignore (next ()); (if is "(" then (incr p; Hashtbl.replace vars (next ()).t (); expect ")")); x
      | "<" when t.close && (match x.e with Name _ -> true | _ -> false) ->
          let rec go depth = if depth > 0 then go (match (next ()).t with "<" -> depth + 1 | ">" -> depth - 1 | ">>" -> depth - 2 | _ -> depth) in
          incr p; go 1;
          postfix ~free ~plain x
      | "{" when (match x.e with Name q -> (not plain) && upper (last q) | _ -> false) ->
          incr p;
          let rec fields l = if is "}" then (incr p; List.rev l) else begin let n = next () in let x = if is ":" then (incr p; exp ~free:true ~plain:false 1) else mk n.line (Name n.t) in (if is "," then incr p); fields (x :: l) end in
          let l = fields [] in
          postfix ~free ~plain (mk t.line (match x.e, l with Name "V", [ v ] -> Value v | _ -> Group l))
      | _ -> x
  (* A name that is no variable: those start with a small letter and are looked up later. *)
  and path x = match x.e with Name q when String.contains q '.' || upper q || q = "vm" || (q <> "" && not (Hashtbl.mem vars q)) -> Some q | _ -> None
  and last q = match String.rindex_opt q '.' with Some i -> String.sub q (i + 1) (String.length q - i - 1) | None -> q
  and primary ~free ~plain =
    let t = cur () in
    if t.kind = 'n' || t.kind = 's' then (incr p; mk t.line (Const t.t))
    else
      match t.t with
      | "(" -> incr p; (match args ")" with [ x ] -> { x with e = (match x.e with Name _ -> Group [ x ] | e -> e) } | l -> mk t.line (Group l))
      | "[" ->
          incr p;
          if is "]" then (incr p; mk t.line (Const t.t))
          else begin
            let x = exp ~free:true ~plain:false 1 in
            if is ";" then (incr p; let n = exp ~free:true ~plain:false 1 in expect "]"; mk t.line (Group [ x; n ])) else ((if is "," then incr p); mk t.line (Group (x :: args "]")))
          end
      | "{" -> block ()
      | "if" ->
          incr p;
          let c = exp ~free:false ~plain:true 1 in
          let y = block () in
          if is "else" then (incr p; let z = if is "if" then primary ~free ~plain else block () in mk t.line (If (c, y, Some z))) else mk t.line (If (c, y, None))
      | "match" -> incr p; let x = exp ~free:false ~plain:true 1 in mk t.line (Match (x, arms ()))
      | "try" -> incr p; let x = block () in expect "catch"; mk t.line (Try (x, arms ()))
      | "loop" ->
          incr p;
          let vs =
            if is "(" then begin
              incr p;
              let rec go l =
                if is ")" then (incr p; List.rev l)
                else begin
                  let n = next () in
                  Hashtbl.replace vars n.t ();
                  (if is ":" then (incr p; ignore (skip_to [ "="; ")" ])));
                  expect "=";
                  let x = exp ~free:true ~plain:false 1 in
                  if is "," then incr p;
                  go ((n.t, x) :: l)
                end
              in
              go []
            end
            else []
          in
          mk t.line (Loop (vs, block ()))
      | "while" -> incr p; let c = exp ~free:false ~plain:true 1 in mk t.line (While (c, block ()))
      | "for" -> incr p; let n = next () in Hashtbl.replace vars n.t (); ignore (skip_to [ "in" ]); expect "in"; let x = exp ~free:false ~plain:true 1 in mk t.line (For (n.t, x, block ()))
      | "scope" | "fork" | "defer" -> incr p; block ()
      | "provide" -> incr p; expect "{"; ignore (skip_to [ "}" ]); expect "}"; block ()
      | "continue" -> incr p; if is "(" && not (cur ()).first then (incr p; mk t.line (Continue (args ")"))) else mk t.line (Continue [])
      | "break" -> incr p; mk t.line Break
      | "fail" -> incr p; mk t.line (Fail (exp ~free ~plain 1))
      | "return" -> incr p; if is "}" || (cur ()).first || is ";" || is "," then mk t.line (Return None) else mk t.line (Return (Some (exp ~free ~plain 1)))
      | s when t.kind = 'i' -> incr p; mk t.line (Name s)
      | _ -> bad "expression"
  and arms () =
    expect "{";
    let rec go l =
      if is "}" then (incr p; List.rev l)
      else begin
        let names = ref [] in
        while not (is "=>") do let t = next () in if t.kind = 'i' && not (upper t.t) && t.t <> "_" && not (is ".") then (names := t.t :: !names; Hashtbl.replace vars t.t ()) done;
        incr p;
        let x = statement () in
        if is "," then incr p;
        go ((!names, x) :: l)
      end
    in
    go []
  and block () =
    let at = (cur ()).line in
    expect "{";
    (* the parameter of a function without a name *)
    if (cur ()).kind = 'i' && (peek 1).t = "=>" then (Hashtbl.replace vars (cur ()).t (); p := !p + 2);
    let rec go l = if is "}" then (incr p; List.rev l) else if is ";" then (incr p; go l) else go (statement () :: l) in
    mk at (Block (go []))
  and statement () =
    let t = cur () in
    match t.t with
    | "let" when t.kind = 'i' ->
        incr p;
        if is "mut" then incr p;
        let n = next () in
        let ty = if is ":" then (incr p; skip_to [ "=" ]) else "" in
        expect "=";
        let x = exp ~free:false ~plain:false 1 in
        Hashtbl.replace vars n.t ();
        mk t.line (Let (n.t, ty, x))
    | _ ->
        let x = exp ~free:false ~plain:false 1 in
        let u = cur () in
        if u.kind = 'p' && (not u.first) && List.mem u.t [ "="; "+="; "-="; "*="; "|="; "&=" ] then begin
          incr p;
          let y = exp ~free:false ~plain:false 1 in
          match x.e with Name n when u.t = "=" -> mk t.line (Assign (n, y)) | _ -> mk t.line (Both [ x; y ])
        end
        else x
  and vars : (string, unit) Hashtbl.t = Hashtbl.create 50 in
  let space = ref "" in
  let fns = ref [] in
  let rec items () =
    let t = cur () in
    if t.kind = 'e' then ()
    else if t.t = "namespace" && t.first then begin
      incr p;
      let b = Buffer.create 10 in
      while not (cur ()).first do Buffer.add_string b (next ()).t done;
      space := Buffer.contents b;
      items ()
    end
    else if t.t = "effect" && t.kind = 'i' then (incr p; ignore (skip_to [ "{" ]); ignore (skip_to [ "}" ]); items ())
    else if t.t = "fn" && t.kind = 'i' then begin
      incr p;
      let b = Buffer.create 10 in
      while not (is "(" || is "<") do Buffer.add_string b (next ()).t done;
      if is "<" then ignore (skip_to [ "(" ]);
      Hashtbl.reset vars;
      expect "(";
      let rec params l =
        if is ")" then (incr p; List.rev l)
        else begin
          if is "mut" || is "move" then incr p;
          let n = (next ()).t in
          Hashtbl.replace vars n ();
          let ty = if is ":" then (incr p; skip_to [ ","; ")" ]) else "" in
          if is "," then incr p;
          params ((n, ty) :: l)
        end
      in
      let params = params [] in
      let result = if is "->" then (incr p; skip_to [ "{"; "needs"; "fails"; ";"; "=" ]) else "" in
      while is "needs" || is "fails" do incr p; expect "{"; ignore (skip_to [ "}" ]); expect "}" done;
      if is "{" then begin
        let name = Buffer.contents b in
        let name = if !space = "" || starts name (!space ^ ".") then name else !space ^ "." ^ name in
        let body = block () in
        fns := { name; params; result; body; file } :: !fns
      end;
      items ()
    end
    else (incr p; items ())
  in
  items ();
  List.rev !fns

(* ---------------------------------------------------------------- what a call gives *)

(** The types of the results of all functions. *)
let results : (string, string) Hashtbl.t = Hashtbl.create 30000
let unknown : (string, unit) Hashtbl.t = Hashtbl.create 10

(** The function that a call of [path] in the function [from] means: the one in the innermost namespace. *)
let rec find from path =
  match String.rindex_opt from '.' with
  | Some i ->
      let space = String.sub from 0 i in
      let n = space ^ "." ^ path in
      if Hashtbl.mem results n then Some n else find space path
  | None -> if Hashtbl.mem results path then Some path else (if not (starts path "std." || starts path "Os." || starts path "Vec.") then Hashtbl.replace unknown path (); None)

(** Functions during which a collection may happen although they return. It starts with these; giving the control to another
    fiber is the same, since that one may allocate. *)
let collects : (string, unit) Hashtbl.t = Hashtbl.create 10000
let () = List.iter (fun n -> Hashtbl.replace collects n ()) [ "VM.collect_new"; "VM.collect_all"; "VM.give" ]

(** While this one runs, nothing moves, and all of its values are part of one that is on the stack. *)
let still = [ "VM.intern_all" ]

let holds_values t = List.mem t [ "V"; "Ex"; "Vec<V>"; "[V]" ] || starts t "[V;"

(* ---------------------------------------------------------------- following a function *)

module M = Map.Make (Int)
module N = Map.Make (String)
module I = Set.Make (Int)

(** For each value: whether a collection may have left it behind, and its places on the stack of roots, as distances from [sp].
    [vars] has the values that are in each variable: none for a number, more than one for an array. *)
type state = { values : (bool * I.t) M.t; vars : int list N.t; ends : int N.t  (** variables like [sp] *) }

let count = ref 0
let fresh () = incr count; !count
let found = ref 0
let collecting = ref 0

let join a b =
  match a, b with
  | None, x | x, None -> x
  | Some a, Some b ->
      let values = ref (M.union (fun _ (x, l) (y, m) -> Some (x || y, I.inter l m)) a.values b.values) in
      let sum s l = List.fold_left (fun (x, l) k -> match M.find_opt k s.values with Some (y, m) -> x || y, Some (match l with None -> m | Some l -> I.inter l m) | None -> x, l) (false, None) l in
      let either _ x y =
        match x, y with
        | Some x, Some y when x = y -> Some x
        | Some x, Some y ->
            let s, l = sum a x and t, m = sum b y in
            let k = fresh () in
            values := M.add k (s || t, match l, m with Some l, Some m -> I.inter l m | Some l, None | None, Some l -> l | None, None -> I.empty) !values;
            Some [ k ]
        | _ -> None
      in
      let vars = N.merge either a.vars b.vars in
      Some { values = !values; vars; ends = a.ends }

(** What counts when a loop is followed once more. *)
let shape = function
  | None -> []
  | Some s -> List.map (fun (n, l) -> n, List.map (fun k -> match M.find_opt k s.values with Some (x, l) -> x, I.elements l | None -> false, []) l) (N.bindings s.vars)

(** Whether a collection may happen before the function returns. With [show], this complains. *)
let follow show (f : fn) =
  let told = Hashtbl.create 5 in
  let returned = ref false in
  let tell at what = if show && not (List.mem f.name still) && not (Hashtbl.mem told (at, what)) then (Hashtbl.replace told (at, what) (); incr found; Printf.printf "%s:%d: %s, in %s\n" f.file at what f.name) in
  let st = ref (Some { values = M.empty; vars = N.empty; ends = N.empty }) in
  let change g = st := Option.map g !st in
  let make () = let k = fresh () in change (fun s -> { s with values = M.add k (false, I.empty) s.values }); [ k ] in
  let check at what l = match !st with Some s when List.exists (fun k -> match M.find_opt k s.values with Some (true, _) -> true | _ -> false) l -> tell at what | _ -> () in
  (* Which place on the stack this is. *)
  let rec place x =
    match x.e, !st with
    | Name n, Some s -> N.find_opt n s.ends
    | Sum (a, { e = Const n; _ }), _ -> (match place a, int_of_string_opt n with Some k, Some n -> Some (k + n) | _ -> None)
    | Sum (a, _), _ -> Option.map (fun k -> if k < 0 then k else -1 - k) (place a) (* at least that far *)
    | _ -> None
  in
  let root k l =
    change (fun s ->
        let values = if k < 0 then s.values else M.map (fun (x, m) -> x, I.remove k m) s.values in
        let k = if k < 0 then -1 - k else k in
        { s with values = List.fold_left (fun v i -> match M.find_opt i v with Some (x, m) -> M.add i (x, I.add k m) v | None -> v) values l })
  in
  (* What starts at place [m] is lost, and values that are in no place below may have moved. *)
  let collect m = if show then incr collecting; change (fun s -> { s with values = M.map (fun (x, l) -> let l = I.filter (fun k -> k < m) l in x || I.is_empty l, l) s.values }) in
  (* Names that a block declares, with what they stood for before, for each block around. *)
  let scopes = ref [] in
  let restore s (n, vars, ends) =
    let put m = function Some x -> N.add n x m | None -> N.remove n m in
    { s with vars = put s.vars vars; ends = put s.ends ends }
  in
  let outside depth = let rec go s = function top :: rest when List.length rest >= depth -> go (List.fold_left restore s top) rest | _ -> s in Option.map (fun s -> go s !scopes) !st in
  let declare n l e =
    (match !st, !scopes with Some s, top :: rest -> scopes := ((n, N.find_opt n s.vars, N.find_opt n s.ends) :: top) :: rest | _ -> ());
    change (fun s -> { s with vars = N.add n l s.vars; ends = (match e with Some k -> N.add n k s.ends | None -> N.remove n s.ends) })
  in
  let scope g = scopes := [] :: !scopes; let r = g () in (match !scopes with top :: rest -> change (fun s -> List.fold_left restore s top); scopes := rest | [] -> ()); r in
  let handlers = ref [] and loops = ref [] in
  let may_fail () = match !handlers with (depth, r) :: _ -> r := join !r (outside depth) | [] -> () in
  (* Follows one of several ways; the result is what each of them gives. *)
  let ways l =
    let start = !st in
    let after = List.map (fun g -> st := start; let r = g () in change (fun s -> { s with vars = N.add "" r s.vars }); !st) l in
    st := List.fold_left join None after;
    match !st with Some s -> let r = N.find "" s.vars in st := Some { s with vars = N.remove "" s.vars }; r | None -> []
  in
  let known n = match !st with Some s -> N.mem n s.vars | None -> true in
  (* The variable "." is never on the stack, so it shows whether there was a collection. *)
  let leave () = (match !st with Some s when List.exists (fun k -> match M.find_opt k s.values with Some (x, _) -> x | None -> false) (Option.value (N.find_opt "." s.vars) ~default:[]) -> returned := true | _ -> ()); st := None in
  let rec exp x =
    match x.e with
    | Const _ -> []
    | Name n -> (match !st with Some s -> let l = Option.value (N.find_opt n s.vars) ~default:[] in check x.at (n ^ " is used after a collection") l; l | None -> [])
    | Field (a, "v") -> exp a
    | Field (a, _) -> ignore (exp a); []
    | Index (a, i) -> let l = exp a in ignore (held x.at [ i ]); l
    | Group l -> held x.at l
    | Both l -> ignore (held x.at l); []
    | Sum (a, b) -> held x.at [ a; b ]
    | Value a -> (match exp a with [] -> make () | l -> l)
    | Method (a, "keep", [ _; p ]) -> let l = match a.e with Name n when not (known n) -> make () | _ -> exp a in (match place p with Some k -> root k l | None -> tell x.at "keep without a place"); l
    | Method ({ e = Name v; _ }, "push", [ a ]) -> let l = exp a in change (fun s -> { s with vars = N.add v (l @ Option.value (N.find_opt v s.vars) ~default:[]) s.vars }); []
    | Method (a, n, l) ->
        if n <> "keep" && List.exists (fun a -> place a <> None) l then tell x.at ("a method with a place on the stack: " ^ n);
        let l = held x.at (a :: l) in
        if n = "at" || n = "clone" then l else []
    | Call (("vm.root" | "vm.st"), [ p; a ]) when place p <> None -> let l = exp a in root (Option.get (place p)) l; []
    | Call ("vm.ld", [ p ]) when place p <> None -> (
        let k = Option.get (place p) in
        match !st with Some s -> (match M.fold (fun i (_, l) r -> if I.mem k l then i :: r else r) s.values [] with [] -> make () | l -> l) | None -> [])
    | Call (("V.block" | "V.of"), l) -> held x.at l
    | Call (("V.int" | "V.bool" | "V.con" | "lit" | "fun"), l) -> ignore (held x.at l); []
    | Call (n, l) ->
        ignore (held x.at l);
        let g = find f.name (if starts n "vm." then "VM." ^ String.sub n 3 (String.length n - 3) else n) in
        (match List.find_map place l with
        | Some m ->
            let before = !st in
            collect (if m >= 0 then m else max_int);
            may_fail ();
            if not (match g with Some g -> Hashtbl.mem collects g | None -> true) then st := before
        | None -> may_fail () (* without a place on the stack it cannot collect *));
        if (match g with Some g -> holds_values (Hashtbl.find results g) | None -> List.exists (fun a -> place a <> None) l) || starts n "vm.alloc" then make () else []
    | If (c, a, b) -> (
        ignore (exp c);
        match b with None -> ignore (ways [ (fun () -> exp a); (fun () -> []) ]); [] | Some b -> ways [ (fun () -> exp a); (fun () -> exp b) ])
    | Match (a, arms) ->
        let l = exp a in
        ways (List.map (fun (names, b) () -> scope (fun () -> List.iter (fun n -> declare n l None) names; exp b)) arms)
    | Try (a, arms) ->
        let r = ref !st in
        handlers := (List.length !scopes, r) :: !handlers;
        ways
          ((fun () -> let l = exp a in handlers := List.tl !handlers; l)
          :: List.map (fun (names, b) () -> st := !r; scope (fun () -> List.iter (fun n -> declare n (if n = "code" then [] else make ()) None) names; exp b)) arms)
    | Loop (vs, body) ->
        let l = List.map (fun (n, a) -> n, exp a) vs in
        List.iter (fun (_, l) -> check x.at "a value waits while something is collected" l) l;
        scope (fun () ->
            List.iter (fun (n, l) -> declare n l None) l;
            again (List.map fst l) (fun () -> ignore (exp body)));
        []
    (* This puts all values of an array on the stack; if it does nothing, there are none. *)
    | While ({ e = Both _; _ }, { e = Block ({ e = Call ("vm.root", [ p; { e = Index ({ e = Name _; _ } as l, _); _ } ]); _ } :: _); _ }) when place p <> None -> root (Option.get (place p)) (exp l); []
    | While (c, body) -> again [] (fun () -> ignore (exp c); stop !st; ignore (exp body); continue []); []
    | For (n, r, body) -> ignore (exp r); again [] (fun () -> stop !st; scope (fun () -> declare n [] None; ignore (exp body)); continue []); []
    | Continue l -> let l = List.map (fun a -> exp a) l in List.iter (check x.at "a value waits while something is collected") l; continue l; []
    | Break -> (match !loops with (depth, _, _, _) :: _ -> stop (outside depth) | [] -> ()); st := None; []
    | Return None -> leave (); []
    | Return (Some a) -> ignore (exp a); leave (); []
    | Fail a -> ignore (exp a); may_fail (); st := None; []
    | Block l -> scope (fun () -> List.fold_left (fun _ a -> exp a) [] l)
    | Let (n, ty, a) ->
        let e = place a in
        let l = if e = None then exp a else [] in
        let e = if e = None && n = "sp" then Some 0 else e in
        declare n (if List.mem ty [ "i64"; "f64"; "bool"; "u32"; "i32"; "f32" ] then [] else l) e;
        []
    | Assign (n, a) -> let l = exp a in change (fun s -> { s with vars = N.add n l s.vars }); []
  (* Several values that are needed together: the first ones wait for the others. *)
  and held at l =
    let r = List.concat_map exp l in
    check at "a value waits while something is collected" r;
    r
  and stop s = match !loops with (_, _, _, stops) :: _ -> stops := join !stops s | [] -> ()
  and continue l =
    (match !loops with
    | (depth, names, more, _) :: _ ->
        let s = outside depth in
        let l = if l = [] then [] else List.combine (List.filteri (fun i _ -> i < List.length l) names) l in
        more := join !more (Option.map (fun s -> { s with vars = List.fold_left (fun v (n, l) -> N.add n l v) s.vars l }) s)
    | [] -> ());
    st := None
  (* Follows a loop until nothing new comes. *)
  and again names body =
    let start = !st in
    let depth = List.length !scopes in
    let more = ref None and stops = ref None in
    let rec go n head =
      st := head;
      loops := (depth, names, more, stops) :: !loops;
      body ();
      loops := List.tl !loops;
      let next = join start !more in
      let next = match head, next with Some _, Some _ -> join head next | _ -> next in
      if n < 20 && shape next <> shape head then go (n + 1) next
    in
    go 0 start;
    st := !stops
  in
  scope (fun () ->
      List.iter
        (fun (n, ty) ->
          let l = if holds_values ty then make () else [] in
          declare n l (if n = "sp" || n = "sp0" then Some 0 else None))
        f.params;
      declare "." (make ()) None;
      ignore (exp f.body);
      leave ());
  !returned

let () =
  let files = List.tl (Array.to_list Sys.argv) in
  let fns = List.concat_map parse files in
  List.iter (fun f -> Hashtbl.replace results f.name f.result) fns;
  let rec find_collecting l =
    let more, rest = List.partition (follow false) l in
    List.iter (fun f -> Hashtbl.replace collects f.name ()) more;
    if more <> [] then find_collecting rest
  in
  find_collecting (List.filter (fun f -> not (Hashtbl.mem collects f.name)) fns);
  List.iter (fun f -> ignore (follow true f)) fns;
  Hashtbl.iter (fun n () -> Printf.printf "not known: %s\n" n) unknown;
  Printf.printf "%d functions can collect and return\n" (Hashtbl.length collects);
  Printf.printf "%d functions in %d files, %d calls that may collect: %d values that a collection may leave behind\n" (List.length fns) (List.length files) !collecting !found;
  if !found > 0 then exit 1
