import React from 'react';
import { Link } from 'react-router-dom';
import { Button } from './ui/button';

export function Navbar() {
  return (
    <header className="bg-white border-b border-gray-200">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between">
        <div className="flex items-center space-x-6">
          <Link to="/" className="text-xl font-bold tracking-tight text-gray-900">
            MetroIsJustABus
          </Link>
          <nav className="flex space-x-4 text-sm font-medium text-gray-600">
            <Link to="/lines" className="hover:text-gray-900">
              Timetables &amp; Lines
            </Link>
            <Link to="/stops" className="hover:text-gray-900">
              Bus Stops
            </Link>
          </nav>
        </div>

        <div className="flex items-center space-x-2">
          <Link to="/register">
            <Button size="sm" data-testid="nav-register-link">
              Create account
            </Button>
          </Link>
        </div>
      </div>
    </header>
  );
}
