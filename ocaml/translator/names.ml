(* OCaml names as Blood names. *)

let keywords =
  "namespace priv fn struct enum const test requires ensures view mut move let if else match loop for recur continue while return break region self Self \
   true false assert fail try provide scope fork all race quote race_ok with_timeout dyn buf simd is as in where from needs fails catch extern service \
   layer bundle default trait impl type linear defer copy clone errdefer shareable pub prop main bool str i8 i16 i32 i64 u8 u16 u32 u64 f16 f32 f64 any"
  |> String.split_on_char ' '

(** Names that generated code uses for the runtime. A name of the source gives way. *)
let runtime =
  [ "vm"; "fun"; "sp"; "lit"; "i63"; "raise"; "endless"; "caught"; "dbg"; "V"; "VM"; "Ex"; "Os"; "M"; "Q"; "I"; "UNIT"; "NIL"; "NONE"; "TRUE"; "FALSE"; "G_DLS";
    (* OCaml's own exceptions *)
    "Out_of_memory"; "Sys_error"; "Failure"; "Invalid_argument"; "End_of_file"; "Division_by_zero"; "Not_found"; "Match_failure"; "Stack_overflow";
    "Sys_blocked_io"; "Assert_failure"; "Undefined_recursive_module" ]

let reserved = Hashtbl.create 100
let () = List.iter (fun s -> Hashtbl.replace reserved s ()) (keywords @ runtime)

let symbol = function
  | '!' -> "bang" | '$' -> "dollar" | '%' -> "percent" | '&' -> "amp" | '*' -> "star" | '+' -> "plus" | '-' -> "minus" | '.' -> "dot"
  | '/' -> "slash" | ':' -> "colon" | '<' -> "lt" | '=' -> "eq" | '>' -> "gt" | '?' -> "quest" | '@' -> "at" | '^' -> "caret" | '|' -> "bar"
  | '~' -> "tilde" | '#' -> "hash" | '(' -> "lparen" | ')' -> "rparen" | '[' -> "lbracket" | ']' -> "rbracket" | '{' -> "lbrace" | '}' -> "rbrace"
  | ';' -> "semi" | ',' -> "comma" | c -> Printf.sprintf "x%02x" (Char.code c)

let is_letter c = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c = '_'
let is_word c = is_letter c || (c >= '0' && c <= '9')

(** The name of a value, a label, a constructor or a module. *)
let ident s =
  if s = "" then "x"
  else if is_letter s.[0] then begin
    let b = Buffer.create 16 in
    let op = ref false in
    String.iter
      (fun c ->
        if is_word c then Buffer.add_char b c
        else if c = '\'' then Buffer.add_char b '_'
        else begin
          (* let* and the like *)
          if not !op then (op := true; Buffer.add_string b "_op");
          Buffer.add_char b '_';
          Buffer.add_string b (symbol c)
        end)
      s;
    let s = Buffer.contents b in
    if Hashtbl.mem reserved s then s ^ "_" else if s = "_" then "u_" else s
  end
  else if is_word s.[0] then "n" ^ s
  else "op_" ^ String.concat "_" (List.map symbol (List.of_seq (String.to_seq s)))

(** Hands out names that differ from each other. *)
let unique used s =
  if not (Hashtbl.mem used s) then (Hashtbl.replace used s (); s)
  else
    let rec go n =
      let t = s ^ string_of_int n in
      if Hashtbl.mem used t then go (n + 1) else (Hashtbl.replace used t (); t)
    in
    let s = if s <> "" && s.[String.length s - 1] >= '0' && s.[String.length s - 1] <= '9' then s ^ "_" else s in
    if not (Hashtbl.mem used s) then (Hashtbl.replace used s (); s) else go 1

(** The last part of the name of a compilation unit: [List] for [Stdlib__List]. *)
let short_unit s =
  let n = String.length s in
  let rec go i = if i + 2 >= n then s else if s.[i] = '_' && s.[i + 1] = '_' then let t = String.sub s (i + 2) (n - i - 2) in go_on t else go (i + 1)
  and go_on t = short t
  and short t =
    let n = String.length t in
    let rec f i = if i + 2 >= n then t else if t.[i] = '_' && t.[i + 1] = '_' && i > 0 then short (String.sub t (i + 2) (n - i - 2)) else f (i + 1) in
    f 0
  in
  String.capitalize_ascii (go 1)

(** Takes a namespace off the names in a piece of code, for a file that says it at the top. *)
let without_space space t =
  if space = "" then t
  else begin
    let p = space ^ "." in
    let n = String.length t and k = String.length p in
    let b = Buffer.create n in
    let rec go i =
      if i < n then
        match t.[i] with
        | '"' ->
            let rec stop j = if j >= n then n else if t.[j] = '\\' then stop (j + 2) else if t.[j] = '"' then j + 1 else stop (j + 1) in
            let j = min n (stop (i + 1)) in
            Buffer.add_substring b t i (j - i);
            go j
        | '/' when i + 1 < n && t.[i + 1] = '/' ->
            let j = try String.index_from t i '\n' with Not_found -> n in
            Buffer.add_substring b t i (j - i);
            go j
        | c when is_letter c && (i = 0 || not (is_word t.[i - 1] || t.[i - 1] = '.')) ->
            if i + k < n && String.sub t i k = p then go (i + k) else word i
        | c -> Buffer.add_char b c; go (i + 1)
    and word i = if i < n && is_word t.[i] then (Buffer.add_char b t.[i]; word (i + 1)) else go i in
    go 0;
    Buffer.contents b
  end
