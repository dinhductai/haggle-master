/** Options for {@link el}: classes, text, attributes and event handlers. */
export interface ElementOptions {
  className?: string;
  text?: string;
  attrs?: Record<string, string>;
  style?: Partial<CSSStyleDeclaration>;
  onClick?: (event: Event) => void;
}

/** Small helper to build interface elements without innerHTML. */
export function el<K extends keyof HTMLElementTagNameMap>(
  tag: K,
  options: ElementOptions = {},
  children: (HTMLElement | string)[] = [],
): HTMLElementTagNameMap[K] {
  const element = document.createElement(tag);
  if (options.className) element.className = options.className;
  if (options.text !== undefined) element.textContent = options.text;
  for (const [name, value] of Object.entries(options.attrs ?? {})) {
    element.setAttribute(name, value);
  }
  if (options.style) Object.assign(element.style, options.style);
  if (options.onClick) element.addEventListener('click', options.onClick);
  if (tag === 'button' && !element.hasAttribute('type')) element.setAttribute('type', 'button');
  element.append(...children);
  return element;
}
