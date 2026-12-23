(* Stands for the library sexp_diff: tlapm's test programs call it when two trees are not the same. It does not show them. *)

module Algo = struct
  let diff ~original:_ ~updated:_ () = ()
end

module Display = struct
  module Layout = struct
    type t = Single_column
  end

  module Display_options = struct
    type t = Layout.t

    let create ?collapse_threshold:_ ?num_shown:_ (l : Layout.t) : t = l
  end

  let display_with_ansi_colors (_ : Display_options.t) () = "the two trees are not the same"
end
