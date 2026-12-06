"use client";

import { KeyboardEvent, useEffect, useId, useRef, useState } from "react";

export type ActionMenuItem = {
  id: string;
  label: string;
  onSelect: () => void;
  danger?: boolean;
  disabled?: boolean;
};

type ActionMenuProps = {
  label: string;
  items: ActionMenuItem[];
};

export function ActionMenu({ label, items }: ActionMenuProps) {
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const itemRefs = useRef<Array<HTMLButtonElement | null>>([]);
  const menuId = useId();

  useEffect(() => {
    if (!open) return;

    function handlePointerDown(event: PointerEvent) {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    }

    function handleFocusIn(event: FocusEvent) {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    }

    document.addEventListener("pointerdown", handlePointerDown);
    document.addEventListener("focusin", handleFocusIn);
    return () => {
      document.removeEventListener("pointerdown", handlePointerDown);
      document.removeEventListener("focusin", handleFocusIn);
    };
  }, [open]);

  function focusEnabledItem(targetIndex: number) {
    const enabledIndices = items
      .map((item, index) => (item.disabled ? -1 : index))
      .filter((index) => index >= 0);

    if (enabledIndices.length === 0) return;

    const clamped = enabledIndices.includes(targetIndex)
      ? targetIndex
      : enabledIndices[0];
    requestAnimationFrame(() => {
      itemRefs.current[clamped]?.focus();
    });
  }

  function openAndFocus(edge: "first" | "last") {
    const enabledIndices = items
      .map((item, index) => (item.disabled ? -1 : index))
      .filter((index) => index >= 0);

    setOpen(true);
    if (enabledIndices.length === 0) return;

    const index = edge === "first"
      ? enabledIndices[0]
      : enabledIndices[enabledIndices.length - 1];
    focusEnabledItem(index);
  }

  function closeMenu(returnFocus: boolean) {
    setOpen(false);
    if (returnFocus) {
      requestAnimationFrame(() => {
        triggerRef.current?.focus();
      });
    }
  }

  function handleTriggerKeyDown(event: KeyboardEvent<HTMLButtonElement>) {
    if (event.key === "ArrowDown") {
      event.preventDefault();
      openAndFocus("first");
    } else if (event.key === "ArrowUp") {
      event.preventDefault();
      openAndFocus("last");
    } else if (event.key === "Escape" && open) {
      event.preventDefault();
      closeMenu(true);
    }
  }

  function handleMenuKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    const enabledIndices = items
      .map((item, index) => (item.disabled ? -1 : index))
      .filter((index) => index >= 0);

    if (event.key === "Escape") {
      event.preventDefault();
      closeMenu(true);
      return;
    }

    if (event.key === "Tab") {
      setOpen(false);
      return;
    }

    if (enabledIndices.length === 0) return;

    const activeElement = document.activeElement;
    const currentIndex = itemRefs.current.findIndex((el) => el === activeElement);
    const currentPos = enabledIndices.indexOf(currentIndex);

    if (event.key === "ArrowDown") {
      event.preventDefault();
      const nextPos = currentPos < 0 ? 0 : (currentPos + 1) % enabledIndices.length;
      focusEnabledItem(enabledIndices[nextPos]);
    } else if (event.key === "ArrowUp") {
      event.preventDefault();
      const prevPos = currentPos < 0
        ? enabledIndices.length - 1
        : (currentPos - 1 + enabledIndices.length) % enabledIndices.length;
      focusEnabledItem(enabledIndices[prevPos]);
    } else if (event.key === "Home") {
      event.preventDefault();
      focusEnabledItem(enabledIndices[0]);
    } else if (event.key === "End") {
      event.preventDefault();
      focusEnabledItem(enabledIndices[enabledIndices.length - 1]);
    }
  }

  return (
    <div className="action-menu" ref={containerRef}>
      <button
        ref={triggerRef}
        type="button"
        className="action-menu-trigger"
        aria-label={label}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls={open ? menuId : undefined}
        onClick={() => {
          if (open) {
            setOpen(false);
          } else {
            openAndFocus("first");
          }
        }}
        onKeyDown={handleTriggerKeyDown}
      >
        <span aria-hidden="true">⋯</span>
      </button>

      {open && (
        <div
          id={menuId}
          className="action-menu-list"
          role="menu"
          aria-label={label}
          onKeyDown={handleMenuKeyDown}
        >
          {items.map((item, index) => (
            <button
              key={item.id}
              ref={(element) => {
                itemRefs.current[index] = element;
              }}
              type="button"
              role="menuitem"
              className={`action-menu-item${item.danger ? " action-menu-item-danger" : ""}`}
              disabled={item.disabled}
              onClick={() => {
                setOpen(false);
                item.onSelect();
              }}
            >
              {item.label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
