import {
  Briefcase, Car, CircleDashed, CircleHelp, Clapperboard, Gift, GraduationCap, HeartPulse, Home, Plane, Repeat, ShoppingBag, ShoppingBasket, Utensils, Zap,
  Coffee, Dumbbell, PawPrint, Baby, Smartphone, Wifi, Fuel, Shirt, Book, Wrench, Landmark, Circle,
} from "lucide-react";

export const ICONS = {
  "shopping-basket": ShoppingBasket, utensils: Utensils, car: Car, zap: Zap, home: Home, "shopping-bag": ShoppingBag, "heart-pulse": HeartPulse,
  "graduation-cap": GraduationCap, clapperboard: Clapperboard, repeat: Repeat, plane: Plane, gift: Gift, briefcase: Briefcase, "circle-dashed": CircleDashed,
  coffee: Coffee, dumbbell: Dumbbell, "paw-print": PawPrint, baby: Baby, smartphone: Smartphone, wifi: Wifi, fuel: Fuel, shirt: Shirt, book: Book, wrench: Wrench, landmark: Landmark,
  "circle-help": CircleHelp, circle: Circle,
};

export function CategoryIcon({ category, size = 36 }) {
  const Icon = ICONS[category?.icon] || CircleHelp;
  const color = category?.color || "#94A3B8";
  return (
    <span className="inline-flex shrink-0 items-center justify-center rounded-xl" style={{ width: size, height: size, background: `${color}1A`, color }}>
      <Icon size={Math.round(size * 0.5)} strokeWidth={2} />
    </span>
  );
}
